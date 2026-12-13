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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.nogorpay.app.R
import com.nogorpay.app.core.AppLock

@Composable
fun LockScreen() {
    val c = LocalPalette.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    ForceSecureWindow()
    val activity = remember(context) { context.findActivity() as? FragmentActivity }
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_subtitle)
    val unlock: () -> Unit = {
        activity?.let { AppLock.prompt(it, title, subtitle) {
            haptics.confirm()
            AppLock.unlock()
        } }
    }
    LaunchedEffect(Unit) { unlock() }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShieldMark(96.dp)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.lock_title), color = c.muted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(32.dp))
        PrimaryButton(stringResource(R.string.lock_unlock)) { unlock() }
    }
}
