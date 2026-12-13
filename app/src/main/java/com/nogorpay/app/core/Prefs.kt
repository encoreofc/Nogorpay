package com.nogorpay.app.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LockMethod { SYSTEM, PIN }

data class PrefsState(
    val lockEnabled: Boolean = false,
    /** SYSTEM: fingerprint, face or the phone's own screen lock. PIN: a PIN made in this app. */
    val lockMethod: LockMethod = LockMethod.SYSTEM,
    /** With a PIN lock: also accept fingerprint or face (never the phone's PIN). */
    val pinBiometric: Boolean = true,
    val lockTimeoutMs: Long = 60_000L,
    val maskAmounts: Boolean = false,
    /** Off by default: the window is marked secure, so screenshots and the recents thumbnail are blocked. */
    val allowScreenshots: Boolean = false,
    val notifyPayments: Boolean = true,
    val setupSeen: Boolean = false,
    val oemConfirmed: Boolean = false,
    /** Keeps the inbox watcher running (shows one quiet notification). On by default. */
    val watchInbox: Boolean = true,
)

/** App settings. Nothing secret lives here. */
class Prefs private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<PrefsState> = _state.asStateFlow()

    @Synchronized
    fun update(change: (PrefsState) -> PrefsState) {
        val next = change(_state.value)
        sp.edit()
            .putBoolean("lock", next.lockEnabled)
            .putString("lock_method", next.lockMethod.name)
            .putBoolean("pin_biometric", next.pinBiometric)
            .putLong("lock_timeout", next.lockTimeoutMs)
            .putBoolean("mask", next.maskAmounts)
            .putBoolean("screenshots", next.allowScreenshots)
            .putBoolean("notify", next.notifyPayments)
            .putBoolean("setup_seen", next.setupSeen)
            .putBoolean("oem_confirmed", next.oemConfirmed)
            .putBoolean("watch_inbox", next.watchInbox)
            .apply()
        _state.value = next
    }

    private fun read() = PrefsState(
        lockEnabled = sp.getBoolean("lock", false),
        lockMethod = runCatching { LockMethod.valueOf(sp.getString("lock_method", null) ?: "SYSTEM") }
            .getOrDefault(LockMethod.SYSTEM),
        pinBiometric = sp.getBoolean("pin_biometric", true),
        lockTimeoutMs = sp.getLong("lock_timeout", 60_000L),
        maskAmounts = sp.getBoolean("mask", false),
        allowScreenshots = sp.getBoolean("screenshots", false),
        notifyPayments = sp.getBoolean("notify", true),
        setupSeen = sp.getBoolean("setup_seen", false),
        oemConfirmed = sp.getBoolean("oem_confirmed", false),
        watchInbox = sp.getBoolean("watch_inbox", true),
    )

    companion object {
        @Volatile private var instance: Prefs? = null

        fun get(context: Context): Prefs = instance ?: synchronized(this) {
            instance ?: Prefs(context.applicationContext).also { instance = it }
        }
    }
}
