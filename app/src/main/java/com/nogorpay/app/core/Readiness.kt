package com.nogorpay.app.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/** What the phone currently allows. Required items must be on for payments to be detected reliably. */
data class Readiness(
    val sms: Boolean,
    val inbox: Boolean,
    val notifications: Boolean,
    val battery: Boolean,
    val autoTime: Boolean,
) {
    val ready: Boolean get() = sms && inbox && battery && autoTime
    val remaining: Int get() = listOf(sms, inbox, battery, autoTime).count { !it }
}

object Permissions {
    fun sms(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    /** Reading messages already on the phone: the safety net when Android does not deliver a live SMS. */
    fun inbox(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun notifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun battery(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    fun autoTime(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 1) == 1

    fun read(context: Context) = Readiness(
        sms = sms(context),
        inbox = inbox(context),
        notifications = notifications(context),
        battery = battery(context),
        autoTime = autoTime(context),
    )
}

sealed interface ServerStatus {
    data object Unknown : ServerStatus
    data object Checking : ServerStatus
    data class Online(val at: Long) : ServerStatus
    data class Problem(val code: String, val at: Long) : ServerStatus
}

/** Turns a server or network error code into a short sentence for the screen. */
fun explainError(code: String): String = when (code) {
    "OFFLINE" -> "No connection to the server"
    "CLOCK_SKEW" -> "Phone date and time are wrong"
    "DEVICE_REVOKED" -> "This device was revoked"
    "UNAUTHORIZED" -> "Pairing code is not valid"
    "TOO_MANY_ATTEMPTS" -> "Too many attempts, wait 15 minutes"
    else -> code
}

fun isAuthFailure(code: String): Boolean = code == "DEVICE_REVOKED" || code == "UNAUTHORIZED"
