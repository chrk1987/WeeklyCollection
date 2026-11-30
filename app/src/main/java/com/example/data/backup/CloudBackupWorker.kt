package com.example.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.WeeklyCollectDatabase
import com.example.data.repository.WeeklyCollectRepository
import kotlinx.coroutines.CancellationException
import java.io.IOException

/** Scheduled Google Drive backup (Daily / Weekly / Monthly), run by WorkManager when online. */
class CloudBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = CloudBackupPrefs(applicationContext)
        val settings = prefs.read()
        val dao = WeeklyCollectDatabase.getInstance(applicationContext).weeklyCollectDao()
        val repository = WeeklyCollectRepository(dao, applicationContext)
        val manager = CloudBackupManager(applicationContext, repository, prefs)

        // Logged out with changes not yet on Drive: upload them as a rescue copy, then wipe
        if (settings.isLoggedOutByOtherDevice) {
            if (!settings.rescuePending || !settings.isSignedIn) return Result.success()
            return try {
                if (manager.retryRescue()) Result.success() else Result.retry()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.retry()
            }
        }

        // Runs for both the schedule and "back up after a change"; Off turns both off.
        // Demo data is never backed up.
        if (!settings.isSignedIn || settings.frequency == BackupFrequency.OFF || repository.isDemoMode()) {
            return Result.success()
        }

        return try {
            manager.backupNow()
            Result.success()
        } catch (e: DeviceLoggedOutException) {
            // Another phone took over this account; this phone is now logged out (see the app's start screen)
            Result.success()
        } catch (e: GoogleSignInRequiredException) {
            // Can't show UI from the background; the Backup screen asks the user to sign in again.
            prefs.recordError("Google access expired. Sign in again to keep backing up.")
            Result.failure()
        } catch (e: CancellationException) {
            throw e
        } catch (e: DriveApiException) {
            // 429 / 5xx are temporary on Google's side; anything else (e.g. 403 Drive API disabled) needs a fix
            if ((e.code == 429 || e.code >= 500) && runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                prefs.recordError("Automatic backup failed: ${e.message}")
                Result.failure()
            }
        } catch (e: IOException) {
            if (runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                prefs.recordError("Automatic backup failed: no connection to Google Drive.")
                Result.failure()
            }
        } catch (e: Exception) {
            prefs.recordError("Automatic backup failed: ${e.message ?: e.javaClass.simpleName}")
            Result.failure()
        }
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
