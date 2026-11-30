package com.example.data.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.repository.WeeklyCollectRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Demo data is never uploaded, so it can never replace an account's real backup. */
class DemoDataNotBackedUpException : IllegalStateException("Demo data is not backed up to Google Drive")

/** Sign-out stopped before anything was deleted: the final backup could not be saved. */
class SignOutBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * WhatsApp-style Google Drive backup: back up the whole database as one JSON file to the
 * signed-in account's hidden app folder, restore it on any phone, and repeat on a schedule.
 *
 * Data safety rules:
 * - One phone owns an account at a time ([DeviceLock]). A phone that was taken over never
 *   overwrites the normal backup; changes it had that Drive did not are uploaded as a separate
 *   rescue copy, and only then is its local data wiped.
 * - Sign-out uploads a final backup and reads it back before the phone's data is cleared.
 */
class CloudBackupManager(
    context: Context,
    private val repository: WeeklyCollectRepository,
    val prefs: CloudBackupPrefs = CloudBackupPrefs(context),
    /** Google authorization; replaced in tests. */
    private val authorize: suspend (email: String) -> DriveAuthOutcome = { email ->
        DriveAuthorizer.authorize(context.applicationContext, email)
    },
    /** Drive client for an access token; replaced in tests (fake Drive server). */
    private val clientFor: (token: String) -> GoogleDriveClient = { GoogleDriveClient(it) },
    /** Withdraws Google Drive access on sign-out; replaced in tests. */
    private val revokeAccess: suspend (email: String) -> Unit = { email ->
        DriveAuthorizer.revokeAccess(context.applicationContext, email)
    }
) {
    private val appContext = context.applicationContext

    private fun thisDevice() = DeviceLock(prefs.deviceId, DeviceLock.thisDeviceName(), System.currentTimeMillis())

    /**
     * Uploads a fresh backup and records its time, size and data fingerprint. Refuses (and logs
     * this phone out, rescuing its unsaved changes) when another phone has taken over the account,
     * so an old phone can never overwrite the new one.
     */
    suspend fun backupNow(): RemoteBackupFile = BACKUP_LOCK.withLock { backupLocked(verify = false) }

    private suspend fun backupLocked(verify: Boolean): RemoteBackupFile {
        val settings = prefs.read()
        if (settings.isLoggedOutByOtherDevice) {
            throw DeviceLoggedOutException(DeviceLock("", settings.loggedOutBy.orEmpty(), settings.loggedOutAtMillis))
        }
        if (repository.isDemoMode()) throw DemoDataNotBackedUpException()
        val myId = prefs.deviceId
        val lock = withDrive { it.readDeviceLock() }
        if (lock != null && lock.deviceId != myId) {
            handleTakenOverLocked(lock)
            throw DeviceLoggedOutException(lock)
        }
        val json = repository.createBackupJson()
        val uploaded = withDrive { drive ->
            if (lock == null) drive.writeDeviceLock(thisDevice()) // first phone on this account
            val file = drive.uploadBackup(json, thisDevice())
            if (verify && drive.downloadBackup(file.id).trim() != json.trim()) {
                throw SignOutBackupException("The backup on Google Drive did not match this phone's data")
            }
            file
        }
        val size = if (uploaded.sizeBytes > 0) uploaded.sizeBytes else json.toByteArray().size.toLong()
        prefs.recordSuccess(System.currentTimeMillis(), size, repository.fingerprintOf(json))
        return uploaded
    }

    /**
     * True when this phone has data that is not in the last backup it saved or restored, i.e.
     * data that would be lost if the phone broke now. An empty phone has nothing to lose.
     */
    suspend fun hasUnsyncedChanges(): Boolean {
        if (!repository.hasAnyData()) return false
        return repository.currentFingerprint() != prefs.syncedFingerprint
    }

    /** The phone that owns this account if it is NOT this one (null = this phone, or nobody yet). */
    suspend fun activeDeviceElsewhere(): DeviceLock? {
        val myId = prefs.deviceId
        return withDrive { it.readDeviceLock() }?.takeIf { it.deviceId != myId }
    }

    /** Makes this phone the active one for the account; the previous phone is logged out on its next check. */
    suspend fun claimThisDevice() {
        withDrive { it.writeDeviceLock(thisDevice()) }
        prefs.clearLoggedOut()
        prefs.setRescuePending(false)
    }

    /**
     * Called when the app opens: if another phone took over, log this one out (rescuing unsaved
     * changes, then wiping its data) and return that phone. Network problems are ignored (the next
     * backup checks again).
     */
    suspend fun checkStillActive(): DeviceLock? {
        val settings = prefs.read()
        if (!settings.isSignedIn || settings.isLoggedOutByOtherDevice) return null
        val other = activeDeviceElsewhere() ?: return null
        BACKUP_LOCK.withLock {
            if (!prefs.read().isLoggedOutByOtherDevice) handleTakenOverLocked(other)
        }
        return other
    }

    /**
     * Another phone owns the account now. Stop all backups, upload this phone's unsaved changes as
     * a rescue copy (never over the normal backup), then wipe the local data. Offline: the rescue
     * stays pending and retries when the phone is online; the data stays (locked) until then.
     */
    private suspend fun handleTakenOverLocked(activeDevice: DeviceLock) {
        prefs.markLoggedOut(activeDevice)
        runCatching {
            WorkManager.getInstance(appContext).apply {
                cancelUniqueWork(WORK_NAME)
                cancelUniqueWork(SOON_WORK_NAME)
            }
        }
        prefs.setRescuePending(true)
        rescueLocked()
    }

    /** Retries a pending rescue upload (logged-out phone back online). True once nothing is pending. */
    suspend fun retryRescue(): Boolean = BACKUP_LOCK.withLock {
        if (!prefs.read().rescuePending) true else rescueLocked()
    }

    private suspend fun rescueLocked(): Boolean {
        if (hasUnsyncedChanges()) {
            val json = repository.createBackupJson()
            try {
                withDrive { it.uploadRescue(json, thisDevice()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                scheduleRescueRetry()
                return false
            }
        }
        // Everything on this phone is on Drive now: protect customer details on a lost/stolen phone
        repository.wipeLocalData(showWelcome = false)
        prefs.setSyncedFingerprint(null)
        prefs.setRescuePending(false)
        runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(RESCUE_WORK_NAME) }
        return true
    }

    private fun scheduleRescueRetry() {
        runCatching {
            val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            // KEEP: called from the rescue worker itself, which retries on its own
            WorkManager.getInstance(appContext).enqueueUniqueWork(RESCUE_WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }

    /**
     * Signs out like WhatsApp's logout: uploads a final backup, reads it back to check it, frees the
     * account for the next phone, then clears all data from this phone and forgets the account.
     * Throws (and deletes nothing) if the backup could not be saved, e.g. offline.
     */
    suspend fun signOut() = BACKUP_LOCK.withLock {
        val settings = prefs.read()
        if (settings.isLoggedOutByOtherDevice) {
            // Another phone owns the account: only this phone's unsaved changes (rescue) must be safe
            if (settings.rescuePending && !rescueLocked()) {
                throw SignOutBackupException("Could not save this phone's changes to Google Drive")
            }
        } else {
            try {
                backupLocked(verify = true)
                withDrive { it.releaseDeviceLock(prefs.deviceId) }
            } catch (e: DeviceLoggedOutException) {
                // Taken over meanwhile: handleTakenOverLocked already ran
                if (prefs.read().rescuePending) {
                    throw SignOutBackupException("Could not save this phone's changes to Google Drive", e)
                }
            }
        }
        repository.wipeLocalData(showWelcome = true)
        runCatching {
            WorkManager.getInstance(appContext).apply {
                cancelUniqueWork(WORK_NAME)
                cancelUniqueWork(SOON_WORK_NAME)
                cancelUniqueWork(RESCUE_WORK_NAME)
            }
        }
        // So the next "Sign in with Google" shows the account picker (switch to another account)
        settings.accountEmail?.let { email -> runCatching { revokeAccess(email) } }
        prefs.clearForSignOut()
    }

    /**
     * Leaves the Google account without uploading anything (exiting demo data, which must not be
     * backed up): stops all backups, frees the account if this phone held it, withdraws Drive access
     * and forgets the account. Backups already on Drive are untouched.
     */
    suspend fun forgetAccountWithoutBackup() = BACKUP_LOCK.withLock {
        val email = prefs.read().accountEmail
        runCatching {
            WorkManager.getInstance(appContext).apply {
                cancelUniqueWork(WORK_NAME)
                cancelUniqueWork(SOON_WORK_NAME)
                cancelUniqueWork(RESCUE_WORK_NAME)
            }
        }
        if (email != null) {
            runCatching { withDrive { it.releaseDeviceLock(prefs.deviceId) } }
            runCatching { revokeAccess(email) }
        }
        prefs.clearForSignOut()
    }

    /**
     * Backs up about a minute after the latest change (when online), so another phone signing in
     * gets nearly current data. Each new change restarts the minute, so a burst is one upload.
     */
    fun scheduleBackupSoon() {
        val settings = prefs.read()
        if (!settings.isSignedIn || settings.isLoggedOutByOtherDevice || settings.frequency == BackupFrequency.OFF) return
        val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(SOON_DELAY_SECONDS, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(appContext)
            .enqueueUniqueWork(SOON_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun latestRemoteBackup(): RemoteBackupFile? = withDrive { it.latestBackup() }

    /** Backups and rescue copies, newest first. */
    suspend fun listRestorable(): List<RemoteBackupFile> = withDrive { it.listRestorable() }

    suspend fun download(file: RemoteBackupFile): String = withDrive { it.downloadBackup(file.id) }

    /** The newest backup's JSON, or null if this Google account has no backup yet. */
    suspend fun downloadLatestBackup(): String? = withDrive { drive ->
        drive.latestBackup()?.let { drive.downloadBackup(it.id) }
    }

    /** Rescue copies from other phones newer than the ones the user already handled. */
    suspend fun unseenRescues(): List<RemoteBackupFile> {
        val myId = prefs.deviceId
        val seen = prefs.seenRescueMillis
        return withDrive { it.listRescues() }.filter { it.modifiedTimeMillis > seen && it.deviceId != myId }
    }

    /** Marks every rescue copy on Drive now as handled (after a restore, or when dismissed). */
    suspend fun markRescuesSeen() {
        val newest = withDrive { it.listRescues() }.maxOfOrNull { it.modifiedTimeMillis } ?: return
        if (newest > prefs.seenRescueMillis) prefs.seenRescueMillis = newest
    }

    /**
     * Replaces all local data with [json]. The current data is first saved as the local snapshot,
     * so More → Backup → Quick Local Snapshot → Restore undoes a wrong restore. Runs under the
     * backup lock so a scheduled backup never captures a half-replaced database. The restored data
     * counts as backed up.
     */
    suspend fun restore(json: String): Boolean = BACKUP_LOCK.withLock {
        repository.saveLocalSnapshot()
        val ok = repository.restoreBackupJson(json)
        if (ok) prefs.setSyncedFingerprint(repository.currentFingerprint())
        ok
    }

    /**
     * Runs [block] with an authorized Drive client for the saved account. A token Drive rejects
     * (expired or revoked) is cleared and retried once; if Drive still rejects it, the user must
     * sign in again.
     */
    private suspend fun <T> withDrive(block: (GoogleDriveClient) -> T): T {
        val email = prefs.read().accountEmail ?: throw GoogleSignInRequiredException(null)
        repeat(2) { attempt ->
            val token = when (val outcome = authorize(email)) {
                is DriveAuthOutcome.Authorized -> outcome.accessToken
                is DriveAuthOutcome.NeedsUserConsent -> throw GoogleSignInRequiredException(outcome.intentSender)
            }
            try {
                return withContext(Dispatchers.IO) { block(clientFor(token)) }
            } catch (e: DriveApiException) {
                if (e.code != 401) throw e
                DriveAuthorizer.invalidateToken(appContext, token)
                if (attempt == 1) throw GoogleSignInRequiredException(null)
            }
        }
        error("unreachable")
    }

    /**
     * Applies the schedule: OFF (or signed out) cancels it. Otherwise the next run is one interval
     * after the last successful backup (immediately if that is already overdue), so changing the
     * frequency never pushes a backup further out.
     */
    fun applySchedule(frequency: BackupFrequency) {
        val workManager = WorkManager.getInstance(appContext)
        val settings = prefs.read()
        if (frequency == BackupFrequency.OFF || !settings.isSignedIn || settings.isLoggedOutByOtherDevice) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val intervalMillis = TimeUnit.DAYS.toMillis(frequency.intervalDays)
        val initialDelay = if (settings.lastBackupMillis <= 0L) intervalMillis
        else (settings.lastBackupMillis + intervalMillis - System.currentTimeMillis()).coerceIn(0L, intervalMillis)
        val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(frequency.intervalDays, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    companion object {
        const val WORK_NAME = "weeklycollect_drive_backup"
        const val SOON_WORK_NAME = "weeklycollect_drive_backup_after_change"
        const val RESCUE_WORK_NAME = "weeklycollect_drive_rescue"
        private const val SOON_DELAY_SECONDS = 60L

        /** One backup/restore at a time across the screen and the background worker. */
        private val BACKUP_LOCK = Mutex()
    }
}
