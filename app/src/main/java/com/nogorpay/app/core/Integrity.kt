package com.nogorpay.app.core

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import java.io.File

enum class CheckId { SCREEN_LOCK, HARDWARE_KEY, ROOT, DEBUG_BUILD, EMULATOR, AUTO_TIME }

data class Check(val id: CheckId, val ok: Boolean)

/**
 * Signals about the phone the app runs on. They are warnings, never a gate:
 * a determined attacker on a rooted phone can hide it, so nothing here blocks delivery.
 */
object Integrity {
    private val suPaths = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/system/sd/xbin/su",
        "/data/local/su", "/data/local/bin/su", "/data/local/xbin/su", "/system/app/Superuser.apk",
    )

    fun scan(context: Context, hardwareKey: Boolean): List<Check> = listOf(
        Check(CheckId.SCREEN_LOCK, context.getSystemService(KeyguardManager::class.java).isDeviceSecure),
        Check(CheckId.HARDWARE_KEY, hardwareKey),
        Check(CheckId.ROOT, !rooted()),
        Check(CheckId.DEBUG_BUILD, (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) == 0),
        Check(CheckId.EMULATOR, !emulator()),
        Check(CheckId.AUTO_TIME, Permissions.autoTime(context)),
    )

    private fun rooted(): Boolean =
        (Build.TAGS?.contains("test-keys") == true) || suPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }

    private fun emulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        return fingerprint.startsWith("generic") || fingerprint.contains("emulator") ||
            Build.HARDWARE.contains("goldfish") || Build.HARDWARE.contains("ranchu") ||
            Build.MODEL.contains("Emulator") || Build.MODEL.contains("Android SDK built for") ||
            Build.PRODUCT.contains("sdk_gphone") || Build.PRODUCT == "sdk"
    }
}
