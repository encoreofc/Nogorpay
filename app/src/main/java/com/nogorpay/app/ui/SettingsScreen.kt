package com.nogorpay.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.nogorpay.app.R
import com.nogorpay.app.core.AppLock
import com.nogorpay.app.core.Audit
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.PrefsState
import com.nogorpay.app.core.Prefs
import com.nogorpay.app.core.SecureStore
import com.nogorpay.app.core.WatchService

private val TimeoutValues = listOf(0L, 30_000L, 60_000L, 300_000L)

@Composable
fun SettingsTab(pairing: Pairing, store: SecureStore, ps: PrefsState, onSecurity: () -> Unit, onReset: () -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val audit = remember { Audit.get(context) }
    val activity = remember(context) { context.findActivity() as? FragmentActivity }
    val lockAvailable = AppLock.available(context)
    val promptTitle = stringResource(R.string.lock_prompt_title)
    val promptSubtitle = stringResource(R.string.lock_prompt_confirm)
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    val hardware = remember { store.hardwareBacked() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineMedium)

        SectionLabel(stringResource(R.string.sec_privacy))
        Panel {
            ToggleRow(
                title = stringResource(R.string.set_lock),
                description = stringResource(if (lockAvailable || ps.lockEnabled) R.string.set_lock_desc else R.string.set_lock_unavailable),
                checked = ps.lockEnabled,
                enabled = lockAvailable || ps.lockEnabled,
            ) { want ->
                // Turning the lock on or off needs the phone owner, not just whoever holds the unlocked app.
                activity?.let {
                    AppLock.prompt(it, promptTitle, promptSubtitle) {
                        prefs.update { state -> state.copy(lockEnabled = want) }
                        audit.log(if (want) "lock_on" else "lock_off", "")
                        AppLock.unlock()
                    }
                }
            }
            if (ps.lockEnabled) {
                Hairline()
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.set_timeout), color = c.muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Segmented(
                        options = listOf(
                            stringResource(R.string.timeout_now),
                            stringResource(R.string.timeout_30s),
                            stringResource(R.string.timeout_1m),
                            stringResource(R.string.timeout_5m),
                        ),
                        selected = TimeoutValues.indexOf(ps.lockTimeoutMs).coerceAtLeast(2),
                    ) { index -> prefs.update { it.copy(lockTimeoutMs = TimeoutValues[index]) } }
                }
            }
            Hairline()
            ToggleRow(
                title = stringResource(R.string.set_mask),
                description = stringResource(R.string.set_mask_desc),
                checked = ps.maskAmounts,
            ) { value -> prefs.update { it.copy(maskAmounts = value) } }
            Hairline()
            ToggleRow(
                title = stringResource(R.string.set_screens),
                description = stringResource(R.string.set_screens_desc),
                checked = ps.allowScreenshots,
            ) { value ->
                prefs.update { it.copy(allowScreenshots = value) }
                audit.log("screenshots", if (value) "allowed" else "blocked")
            }
            Hairline()
            ToggleRow(
                title = stringResource(R.string.set_haptics),
                description = stringResource(R.string.set_haptics_desc),
                checked = haptics.enabled,
            ) { value -> haptics.update(value) }
            Hairline()
            ToggleRow(
                title = stringResource(R.string.set_notify),
                description = stringResource(R.string.set_notify_desc),
                checked = ps.notifyPayments,
            ) { value -> prefs.update { it.copy(notifyPayments = value) } }
            Hairline()
            ToggleRow(
                title = stringResource(R.string.set_watch),
                description = stringResource(R.string.set_watch_desc),
                checked = ps.watchInbox,
            ) { value ->
                prefs.update { it.copy(watchInbox = value) }
                audit.log("watcher", if (value) "on" else "off")
                if (value) WatchService.ensureRunning(context) else WatchService.stop(context)
            }
        }

        SectionLabel(stringResource(R.string.sec_device))
        Panel {
            InfoRow(stringResource(R.string.dev_server), pairing.host)
            Hairline()
            InfoRow(stringResource(R.string.dev_id), pairing.deviceId.take(6) + "\u2026" + pairing.deviceId.takeLast(4))
            Hairline()
            InfoRow(
                stringResource(R.string.dev_key),
                stringResource(if (hardware) R.string.key_hardware else R.string.key_software),
                if (hardware) Tone.Ok else Tone.Muted,
            )
            Hairline()
            InfoRow(stringResource(R.string.dev_version), version)
        }

        SectionLabel(stringResource(R.string.sec_security))
        Panel {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onSecurity).padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sec_check_log))
                    Text(stringResource(R.string.sec_check_log_desc), color = c.muted, style = MaterialTheme.typography.bodySmall)
                }
                Text("\u203A", color = c.muted)
            }
        }

        SectionLabel(stringResource(R.string.sec_data))
        SecondaryButton(stringResource(R.string.data_clear)) { confirmClear = true }
        Text(
            stringResource(R.string.data_clear_desc),
            color = c.muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
        )
        SecondaryButton(stringResource(R.string.data_disconnect), danger = true) { confirmDisconnect = true }
        Spacer(Modifier.height(32.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = c.surface, titleContentColor = c.text, textContentColor = c.muted,
            title = { Text(stringResource(R.string.clear_title)) },
            text = { Text(stringResource(R.string.clear_body)) },
            confirmButton = {
                TextButton(onClick = {
                    Outbox.get(context).clearFinished()
                    audit.log("history_cleared", "")
                    confirmClear = false
                }) { Text(stringResource(R.string.clear_confirm), color = c.bad) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel), color = c.muted) } },
        )
    }
    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = c.surface, titleContentColor = c.text, textContentColor = c.muted,
            title = { Text(stringResource(R.string.disconnect_title)) },
            text = { Text(stringResource(R.string.disconnect_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDisconnect = false; onReset() }) {
                    Text(stringResource(R.string.disconnect_confirm), color = c.bad)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text(stringResource(R.string.cancel), color = c.muted) } },
        )
    }
}
