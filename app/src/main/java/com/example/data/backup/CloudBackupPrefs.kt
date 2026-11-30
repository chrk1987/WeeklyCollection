package com.example.data.backup

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** How often the automatic Google Drive backup runs (like WhatsApp's "Back up to Google Drive"). */
enum class BackupFrequency(val label: String, val intervalDays: Long) {
    OFF("Off", 0),
    DAILY("Daily", 1),
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30);

    companion object {
        fun fromName(name: String?): BackupFrequency =
            entries.firstOrNull { it.name == name } ?: OFF
    }
}

/** Google Drive backup settings and the result of the last backup. */
data class CloudBackupSettings(
    /** Google account the backups go to; null = not signed in. */
    val accountEmail: String? = null,
    val frequency: BackupFrequency = BackupFrequency.OFF,
    val lastBackupMillis: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    /** Last failure from a manual or scheduled backup; cleared by the next success. */
    val lastError: String? = null,
    /** Set when another phone signed in with this account and took over (this phone is logged out). */
    val loggedOutBy: String? = null,
    val loggedOutAtMillis: Long = 0L,
    /**
     * Logged out with changes that are not on Drive yet; they upload as a rescue copy as soon as
     * the phone is online, and only then is this phone's data wiped.
     */
    val rescuePending: Boolean = false
) {
    val isSignedIn: Boolean get() = accountEmail != null
    val isLoggedOutByOtherDevice: Boolean get() = loggedOutBy != null
}

/**
 * Stored in its own SharedPreferences file so it survives a data restore and is not
 * touched by the seeding flags in `weekly_collect_prefs`.
 */
class CloudBackupPrefs(context: Context, prefsName: String = PREFS_NAME) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun read(): CloudBackupSettings = CloudBackupSettings(
        accountEmail = prefs.getString(KEY_EMAIL, null),
        frequency = BackupFrequency.fromName(prefs.getString(KEY_FREQUENCY, null)),
        lastBackupMillis = prefs.getLong(KEY_LAST_MILLIS, 0L),
        lastBackupSizeBytes = prefs.getLong(KEY_LAST_SIZE, 0L),
        lastError = prefs.getString(KEY_LAST_ERROR, null),
        loggedOutBy = prefs.getString(KEY_LOGGED_OUT_BY, null),
        loggedOutAtMillis = prefs.getLong(KEY_LOGGED_OUT_AT, 0L),
        rescuePending = prefs.getBoolean(KEY_RESCUE_PENDING, false)
    )

    /** Fingerprint of the data last saved to (or restored from) Drive; see WeeklyCollectRepository.fingerprintOf. */
    val syncedFingerprint: String?
        get() = prefs.getString(KEY_SYNCED_FINGERPRINT, null)

    fun setSyncedFingerprint(fingerprint: String?) {
        prefs.edit().apply {
            if (fingerprint == null) remove(KEY_SYNCED_FINGERPRINT) else putString(KEY_SYNCED_FINGERPRINT, fingerprint)
        }.apply()
    }

    fun setRescuePending(pending: Boolean) {
        prefs.edit().putBoolean(KEY_RESCUE_PENDING, pending).commit()
    }

    /** Newest rescue copy (Drive modified time) the user has already restored or dismissed. */
    var seenRescueMillis: Long
        get() = prefs.getLong(KEY_SEEN_RESCUE, 0L)
        set(value) { prefs.edit().putLong(KEY_SEEN_RESCUE, value).apply() }

    /**
     * Signed out on purpose: forget the account and everything about its backups. The schedule
     * choice and this phone's device id stay.
     */
    fun clearForSignOut() {
        prefs.edit()
            .remove(KEY_EMAIL)
            .remove(KEY_LAST_MILLIS)
            .remove(KEY_LAST_SIZE)
            .remove(KEY_LAST_ERROR)
            .remove(KEY_LOGGED_OUT_BY)
            .remove(KEY_LOGGED_OUT_AT)
            .remove(KEY_RESCUE_PENDING)
            .remove(KEY_SYNCED_FINGERPRINT)
            .remove(KEY_SEEN_RESCUE)
            .commit()
    }

    /** Random id created once per install; identifies this phone in [DeviceLock]. */
    val deviceId: String
        get() = prefs.getString(KEY_DEVICE_ID, null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).commit()
        }

    /** Another phone took over: stop backing up from this one. The account email is kept for "log in again". */
    fun markLoggedOut(activeDevice: DeviceLock) {
        prefs.edit()
            .putString(KEY_LOGGED_OUT_BY, activeDevice.deviceName)
            .putLong(KEY_LOGGED_OUT_AT, activeDevice.claimedAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis())
            .remove(KEY_LAST_ERROR)
            .apply()
    }

    fun clearLoggedOut() {
        prefs.edit().remove(KEY_LOGGED_OUT_BY).remove(KEY_LOGGED_OUT_AT).apply()
    }

    /** Emits the current settings, then again whenever they change (including from the worker). */
    fun observe(): Flow<CloudBackupSettings> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(read()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(read())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun setAccount(email: String?) {
        prefs.edit().apply {
            if (email == null) remove(KEY_EMAIL) else putString(KEY_EMAIL, email)
            remove(KEY_LAST_ERROR)
        }.apply()
    }

    /** False until a schedule was picked (by the user or the first-sign-in default). */
    fun isFrequencyChosen(): Boolean = prefs.contains(KEY_FREQUENCY)

    fun setFrequency(frequency: BackupFrequency) {
        prefs.edit().putString(KEY_FREQUENCY, frequency.name).apply()
    }

    fun recordSuccess(atMillis: Long, sizeBytes: Long, fingerprint: String? = null) {
        prefs.edit()
            .putLong(KEY_LAST_MILLIS, atMillis)
            .putLong(KEY_LAST_SIZE, sizeBytes)
            .remove(KEY_LAST_ERROR)
            .apply {
                if (fingerprint != null) putString(KEY_SYNCED_FINGERPRINT, fingerprint)
            }
            .apply()
    }

    fun recordError(message: String) {
        prefs.edit().putString(KEY_LAST_ERROR, message).apply()
    }

    companion object {
        const val PREFS_NAME = "weekly_collect_cloud_backup"
        private const val KEY_EMAIL = "account_email"
        private const val KEY_FREQUENCY = "frequency"
        private const val KEY_LAST_MILLIS = "last_backup_millis"
        private const val KEY_LAST_SIZE = "last_backup_size"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_LOGGED_OUT_BY = "logged_out_by"
        private const val KEY_LOGGED_OUT_AT = "logged_out_at"
        private const val KEY_RESCUE_PENDING = "rescue_pending"
        private const val KEY_SYNCED_FINGERPRINT = "synced_fingerprint"
        private const val KEY_SEEN_RESCUE = "seen_rescue_millis"
    }
}
