package com.nogorpay.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.nogorpay.app.core.AppLock
import com.nogorpay.app.core.Prefs
import com.nogorpay.app.core.PrefsState
import com.nogorpay.app.ui.App
import com.nogorpay.app.ui.NogorTheme
import kotlinx.coroutines.launch

/** FragmentActivity, because the system biometric prompt needs one. */
class MainActivity : FragmentActivity() {
    private val prefs by lazy { Prefs.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLock.begin(prefs.state.value)
        applyScreenshotPolicy(prefs.state.value)
        lifecycleScope.launch { prefs.state.collect { applyScreenshotPolicy(it) } }
        enableEdgeToEdge()
        setContent { NogorTheme { App() } }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onStart(prefs.state.value)
    }

    override fun onStop() {
        super.onStop()
        // A rotation is not the person leaving the app.
        if (!isChangingConfigurations) AppLock.onStop()
    }

    /** Payment data stays out of screenshots, screen recording and the recent-apps preview unless the person allows it. */
    private fun applyScreenshotPolicy(state: PrefsState) {
        if (state.allowScreenshots) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
