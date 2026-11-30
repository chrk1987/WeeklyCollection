package com.example.data.backup

import android.os.Build
import org.json.JSONObject

/**
 * The phone that currently owns a Google account's WeeklyCollect data (one active phone per
 * account, like WhatsApp). Stored on Drive next to the backup as `weeklycollect_active_device.json`.
 */
data class DeviceLock(
    val deviceId: String,
    val deviceName: String,
    val claimedAtMillis: Long
) {
    fun toJson(): String = JSONObject()
        .put("deviceId", deviceId)
        .put("deviceName", deviceName)
        .put("claimedAtMillis", claimedAtMillis)
        .toString()

    companion object {
        fun fromJson(text: String): DeviceLock? = runCatching {
            val obj = JSONObject(text)
            DeviceLock(
                deviceId = obj.getString("deviceId"),
                deviceName = obj.optString("deviceName", "another phone").ifBlank { "another phone" },
                claimedAtMillis = obj.optLong("claimedAtMillis", 0L)
            )
        }.getOrNull()

        /** e.g. "Xiaomi 22041216I". */
        fun thisDeviceName(): String {
            val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
            val model = Build.MODEL.orEmpty()
            return when {
                model.isBlank() -> maker.ifBlank { "Android phone" }
                model.startsWith(maker, ignoreCase = true) -> model
                else -> "$maker $model".trim()
            }
        }
    }
}

/** This phone is no longer the active one: another phone signed in with the same Google account. */
class DeviceLoggedOutException(val activeDevice: DeviceLock) :
    Exception("WeeklyCollect is now active on ${activeDevice.deviceName}")
