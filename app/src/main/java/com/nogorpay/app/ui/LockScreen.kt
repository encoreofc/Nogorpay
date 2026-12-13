package com.nogorpay.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.nogorpay.app.R
import com.nogorpay.app.core.AppLock
import com.nogorpay.app.core.LockMethod
import com.nogorpay.app.core.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LockScreen() {
    val context = LocalContext.current
    val ps by Prefs.get(context).state.collectAsState()
    if (ps.lockMethod == LockMethod.PIN) {
        PinEntryScreen(
            title = stringResource(R.string.pin_enter),
            biometric = ps.pinBiometric,
            onCancel = null,
            onSuccess = { AppLock.unlock() },
        )
    } else {
        PhoneLock()
    }
}

/** Fingerprint, face or the phone's own screen lock, through the system prompt. */
@Composable
private fun PhoneLock() {
    val c = LocalPalette.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    ForceSecureWindow()
    val activity = remember(context) { context.findActivity() as? FragmentActivity }
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_subtitle)
    var open by remember { mutableStateOf(false) }
    val unlock: () -> Unit = {
        activity?.let {
            AppLock.prompt(it, title, subtitle) {
                haptics.confirm()
                open = true
                scope.launch {
                    delay(260)
                    AppLock.unlock()
                }
            }
        }
    }
    LaunchedEffect(Unit) { unlock() }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LockMark(open = open, boxSize = 112.dp)
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.lock_title), color = c.muted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(40.dp))
        PrimaryButton(stringResource(R.string.lock_unlock)) { unlock() }
    }
}
