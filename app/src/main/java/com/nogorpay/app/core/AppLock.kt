package com.nogorpay.app.core

import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Locks the screens, not the receiver: payments keep being detected and delivered while the app is locked.
 * Uses fingerprint, face, or the phone's own PIN, pattern or password.
 */
object AppLock {
    private val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var started = false
    private var leftAt = 0L

    /** First launch of this process: start locked if the lock is on. */
    @Synchronized
    fun begin(state: PrefsState) {
        if (started) return
        started = true
        _locked.value = state.lockEnabled
    }

    fun onStop() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun onStart(state: PrefsState) {
        if (!state.lockEnabled) {
            _locked.value = false
            return
        }
        if (leftAt != 0L && SystemClock.elapsedRealtime() - leftAt >= state.lockTimeoutMs) _locked.value = true
    }

    fun unlock() {
        _locked.value = false
        leftAt = 0L
    }

    /** False when the phone has no screen lock or biometric enrolled. */
    fun available(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS

    /** Fingerprint or face is enrolled and usable (without falling back to the phone's PIN). */
    fun biometricAvailable(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS

    /** Biometric only, with a button that hands control back to the app's own PIN pad. */
    fun promptBiometric(activity: FragmentActivity, title: String, negative: String, onSuccess: () -> Unit) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .setNegativeButtonText(negative)
            .setConfirmationRequired(false)
            .build()
        runCatching {
            BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(info)
        }
    }

    fun prompt(activity: FragmentActivity, title: String, subtitle: String, onSuccess: () -> Unit) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(false)
            .build()
        runCatching {
            BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(info)
        }
    }
}
