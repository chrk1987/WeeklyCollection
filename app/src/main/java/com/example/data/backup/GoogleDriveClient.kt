package com.example.data.backup

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A backup file stored in the app's hidden Google Drive folder. */
data class RemoteBackupFile(
    val id: String,
    val sizeBytes: Long,
    val modifiedTimeMillis: Long,
    /** Phone that uploaded it, e.g. "Xiaomi 22041216I"; null for backups from older app versions. */
    val deviceName: String? = null,
    val deviceId: String? = null,
    /**
     * Uploaded by a phone after another phone took the account over: changes it had made that were
     * not in the normal backup yet. Restorable like a normal backup.
     */
    val isRescue: Boolean = false
)

/** The signed-in Google account, from Drive's "about" resource. */
data class GoogleAccountInfo(val email: String?, val displayName: String?)

/** HTTP failure from the Drive API. 401 means the access token is expired or revoked. */
class DriveApiException(val code: Int, message: String) : IOException(message)

/**
 * Minimal Google Drive v3 REST client for the `appDataFolder` space (scope `drive.appdata`).
 * Files there are private to this app: the user cannot see or edit them in the Drive UI,
 * which is how WhatsApp stores its backups too.
 *
 * Blocking calls; run them on Dispatchers.IO.
 */
class GoogleDriveClient(
    private val accessToken: String,
    private val apiBase: String = "https://www.googleapis.com/drive/v3",
    private val uploadBase: String = "https://www.googleapis.com/upload/drive/v3"
) {

    /** Backups, newest first. */
    fun listBackups(): List<RemoteBackupFile> = listFiles(BACKUP_FILE_NAME)

    fun latestBackup(): RemoteBackupFile? = listBackups().firstOrNull()

    /** Rescue copies from phones that were taken over, newest first. */
    fun listRescues(): List<RemoteBackupFile> = listFiles(RESCUE_FILE_NAME, isRescue = true)

    /** Everything that can be restored (backups and rescue copies), newest first. */
    fun listRestorable(): List<RemoteBackupFile> =
        (listBackups() + listRescues()).sortedByDescending { it.modifiedTimeMillis }

    /**
     * Uploads [json] as a new backup, then removes old copies, keeping the newest
     * [KEEP_BACKUPS] (the new one plus older ones as a safety net). Files are only
     * deleted after the new one is stored, and never ones newer than it, so two overlapping
     * uploads cannot delete each other.
     */
    fun uploadBackup(json: String, from: DeviceLock? = null): RemoteBackupFile =
        uploadJson(BACKUP_FILE_NAME, json, KEEP_BACKUPS, from)

    /** Uploads the changes of a phone that was taken over, without touching the normal backups. */
    fun uploadRescue(json: String, from: DeviceLock): RemoteBackupFile =
        uploadJson(RESCUE_FILE_NAME, json, KEEP_BACKUPS, from, isRescue = true)

    /** Which phone currently owns this Google account's backup, or null if none claimed it yet. */
    fun readDeviceLock(): DeviceLock? {
        val file = listFiles(DEVICE_LOCK_FILE_NAME).firstOrNull() ?: return null
        return DeviceLock.fromJson(downloadBackup(file.id))
    }

    /** Makes [lock] the active phone (newest lock file wins; older ones are removed). */
    fun writeDeviceLock(lock: DeviceLock) {
        uploadJson(DEVICE_LOCK_FILE_NAME, lock.toJson(), keep = 1)
    }

    /**
     * Signing out: frees the account so the next phone to sign in restores without a "move"
     * warning. Only removes the lock while [deviceId] still owns it. Returns true if removed.
     */
    fun releaseDeviceLock(deviceId: String): Boolean {
        val locks = listFiles(DEVICE_LOCK_FILE_NAME)
        val newest = locks.firstOrNull() ?: return false
        if (DeviceLock.fromJson(downloadBackup(newest.id))?.deviceId != deviceId) return false
        locks.forEach { deleteFile(it.id) }
        return true
    }

    /** Files called [name] in the app folder, newest first. */
    private fun listFiles(name: String, isRescue: Boolean = false): List<RemoteBackupFile> {
        val query = "name = '$name' and trashed = false"
        val url = "$apiBase/files?spaces=appDataFolder" +
            "&q=${enc(query)}" +
            "&orderBy=${enc("modifiedTime desc")}" +
            "&fields=${enc("files(id,size,modifiedTime,appProperties)")}" +
            "&pageSize=20"
        val body = request("GET", url)
        val files = JSONObject(body).optJSONArray("files") ?: return emptyList()
        return (0 until files.length()).map { parseFile(files.getJSONObject(it), isRescue) }
            .sortedByDescending { it.modifiedTimeMillis }
    }

    private fun uploadJson(
        name: String,
        json: String,
        keep: Int,
        from: DeviceLock? = null,
        isRescue: Boolean = false
    ): RemoteBackupFile {
        val boundary = "weeklycollect-${System.nanoTime()}"
        val metadata = JSONObject()
            .put("name", name)
            .put("mimeType", "application/json")
            .put("parents", org.json.JSONArray().put("appDataFolder"))
        if (from != null) {
            metadata.put("appProperties", JSONObject().put("deviceId", from.deviceId).put("deviceName", from.deviceName))
        }
        val multipart = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadata.toString()).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(json).append("\r\n")
            append("--").append(boundary).append("--\r\n")
        }
        val url = "$uploadBase/files?uploadType=multipart&fields=${enc("id,size,modifiedTime,appProperties")}"
        val body = request(
            method = "POST",
            url = url,
            contentType = "multipart/related; boundary=$boundary",
            payload = multipart.toByteArray(Charsets.UTF_8)
        )
        val uploaded = parseFile(JSONObject(body), isRescue)

        // A failed cleanup is harmless: readers always use the newest file, the next upload retries it.
        runCatching {
            listFiles(name, isRescue)
                .drop(keep)
                .filter { it.id != uploaded.id && it.modifiedTimeMillis < uploaded.modifiedTimeMillis }
                .forEach { deleteFile(it.id) }
        }
        return uploaded
    }

    fun downloadBackup(fileId: String): String =
        request("GET", "$apiBase/files/${enc(fileId)}?alt=media")

    fun deleteFile(fileId: String) {
        request("DELETE", "$apiBase/files/${enc(fileId)}")
    }

    /** The signed-in user's email and name, from the Drive "about" resource. */
    fun accountInfo(): GoogleAccountInfo {
        val body = request("GET", "$apiBase/about?fields=${enc("user(emailAddress,displayName)")}")
        val user = JSONObject(body).optJSONObject("user")
        return GoogleAccountInfo(
            email = user?.optString("emailAddress")?.trim()?.ifBlank { null },
            displayName = user?.optString("displayName")?.trim()?.ifBlank { null }
        )
    }

    private fun request(
        method: String,
        url: String,
        contentType: String? = null,
        payload: ByteArray? = null
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            if (payload != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
                setFixedLengthStreamingMode(payload.size)
            }
        }
        try {
            payload?.let { bytes -> conn.outputStream.use { it.write(bytes) } }
            val code = conn.responseCode
            if (code !in 200..299) {
                val error = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw DriveApiException(code, "Google Drive error $code: ${error.take(300)}")
            }
            return conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }

    private fun parseFile(obj: JSONObject, isRescue: Boolean = false): RemoteBackupFile {
        val props = obj.optJSONObject("appProperties")
        return RemoteBackupFile(
            id = obj.getString("id"),
            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
            modifiedTimeMillis = parseRfc3339(obj.optString("modifiedTime", "")),
            deviceName = props?.optString("deviceName")?.ifBlank { null },
            deviceId = props?.optString("deviceId")?.ifBlank { null },
            isRescue = isRescue
        )
    }

    companion object {
        const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_FILE_NAME = "weeklycollect_backup.json"
        /** Backups kept on Drive (and, separately, rescue copies); older ones are deleted. */
        const val KEEP_BACKUPS = 5
        const val RESCUE_FILE_NAME = "weeklycollect_rescue.json"
        const val DEVICE_LOCK_FILE_NAME = "weeklycollect_active_device.json"

        private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

        /** Parses Drive timestamps like `2026-11-30T10:15:30.123Z`. Returns 0 if unparseable. */
        internal fun parseRfc3339(text: String): Long {
            if (text.isBlank()) return 0L
            return runCatching {
                val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
                format.timeZone = java.util.TimeZone.getTimeZone("UTC")
                val base = format.parse(text.substring(0, 19))!!.time
                val millis = Regex("""\.(\d{1,3})""").find(text.substring(19))
                    ?.groupValues?.get(1)?.padEnd(3, '0')?.toLong() ?: 0L
                base + millis
            }.getOrDefault(0L)
        }
    }
}
