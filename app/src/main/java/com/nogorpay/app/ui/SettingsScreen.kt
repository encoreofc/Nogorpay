package com.nogorpay.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.nogorpay.app.R
import com.nogorpay.app.core.AppLock
import com.nogorpay.app.core.Audit
import com.nogorpay.app.core.LockMethod
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.PinStore
import com.nogorpay.app.core.Prefs
import com.nogorpay.app.core.PrefsState
import com.nogorpay.app.core.SecureStore
import com.nogorpay.app.core.WatchService

private val TimeoutValues = listOf(0L, 30_000L, 60_000L, 300_000L)

@Composable
fun SettingsTab(pairing: Pairing, store: SecureStore, ps: PrefsState, onOverlay: (Overlay) -> Unit, onReset: () -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val audit = remember { Audit.get(context) }
    val pins = remember { PinStore(context) }
    val activity = remember(context) { context.findActivity() as? FragmentActivity }
    val systemLockAvailable = AppLock.available(context)
    val fingerprintAvailable = remember { AppLock.biometricAvailable(context) }
    val promptTitle = stringResource(R.string.lock_prompt_title)
    val promptSubtitle = stringResource(R.string.lock_prompt_confirm)
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    val hardware = remember { store.hardwareBacked() }
    val usingPin = ps.lockEnabled && ps.lockMethod == LockMethod.PIN

    // Changing the lock needs the phone's owner, not just whoever holds the unlocked app:
    // the PIN when the lock is a PIN, otherwise the phone's own fingerprint, face or screen lock.
    val owner: (() -> Unit) -> Unit = { action ->
        if (usingPin) {
            onOverlay(Overlay.Gate(action))
        } else {
            activity?.let { AppLock.prompt(it, promptTitle, promptSubtitle) { action() } }
        }
    }
    val enableLock: (LockMethod) -> Unit = { method ->
        prefs.update { it.copy(lockEnabled = true, lockMethod = method) }
        audit.log("lock_on", method.name.lowercase())
        AppLock.unlock()
    }
    val disableLock: () -> Unit = {
        prefs.update { it.copy(lockEnabled = false, lockMethod = LockMethod.SYSTEM) }
        pins.clear()
        audit.log("lock_off", "")
        AppLock.unlock()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        ScreenTitle(stringResource(R.string.tab_settings))

        SectionLabel(stringResource(R.string.sec_privacy))
        Panel {
            ToggleRow(
                title = stringResource(R.string.set_lock),
                icon = I.Lock,
                checked = ps.lockEnabled,
            ) { want ->
                if (want) {
                    if (systemLockAvailable) {
                        owner { enableLock(LockMethod.SYSTEM) }
                    } else {
                        onOverlay(Overlay.PinSetup { enableLock(LockMethod.PIN) })
                    }
                } else {
                    owner { disableLock() }
                }
            }
            AnimatedVisibility(
                visible = ps.lockEnabled,
                enter = fadeIn(tween(200)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(220, easing = FastOutSlowInEasing)),
            ) {
                Column {
                    Hairline(start = 58.dp)
                    if (systemLockAvailable) {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                            Text(stringResource(R.string.set_unlock_with), color = c.muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Segmented(
                                options = listOf(stringResource(R.string.method_system), stringResource(R.string.method_pin)),
                                selected = if (usingPin) 1 else 0,
                            ) { index ->
                                if (index == 1 && !usingPin) {
                                    owner {
                                        onOverlay(Overlay.PinSetup {
                                            prefs.update { it.copy(lockMethod = LockMethod.PIN) }
                                            audit.log("lock_method", "pin")
                                        })
                                    }
                                } else if (index == 0 && usingPin) {
                                    owner {
                                        pins.clear()
                                        prefs.update { it.copy(lockMethod = LockMethod.SYSTEM) }
                                        audit.log("lock_method", "system")
                                    }
                                }
                            }
                        }
                    } else {
                        FactRow(I.Key, stringResource(R.string.set_unlock_with), stringResource(R.string.method_pin))
                    }
                    if (usingPin) {
                        Hairline(start = 58.dp)
                        NavRow(I.Key, stringResource(R.string.pin_change)) {
                            owner {
                                onOverlay(Overlay.PinSetup { audit.log("pin_changed", "") })
                            }
                        }
                        if (fingerprintAvailable) {
                            Hairline(start = 58.dp)
                            ToggleRow(
                                title = stringResource(R.string.pin_biometric),
                                icon = I.Fingerprint,
                                checked = ps.pinBiometric,
                            ) { value -> prefs.update { it.copy(pinBiometric = value) } }
                        }
                    }
                    Hairline(start = 58.dp)
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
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
            }
            Hairline(start = 58.dp)
            ToggleRow(
                title = stringResource(R.string.set_mask),
                description = stringResource(R.string.set_mask_desc),
                icon = I.EyeOff,
                checked = ps.maskAmounts,
            ) { value -> prefs.update { it.copy(maskAmounts = value) } }
            Hairline(start = 58.dp)
            ToggleRow(
                title = stringResource(R.string.set_screens),
                description = stringResource(R.string.set_screens_desc),
                icon = I.Camera,
                checked = ps.allowScreenshots,
            ) { value ->
                prefs.update { it.copy(allowScreenshots = value) }
                audit.log("screenshots", if (value) "allowed" else "blocked")
            }
        }

        SectionLabel(stringResource(R.string.sec_app))
        Panel {
            ToggleRow(
                title = stringResource(R.string.set_haptics),
                icon = I.Vibrate,
                checked = haptics.enabled,
            ) { value -> haptics.update(value) }
            Hairline(start = 58.dp)
            ToggleRow(
                title = stringResource(R.string.set_notify),
                icon = I.Bell,
                checked = ps.notifyPayments,
            ) { value -> prefs.update { it.copy(notifyPayments = value) } }
            Hairline(start = 58.dp)
            ToggleRow(
                title = stringResource(R.string.set_watch),
                description = stringResource(R.string.set_watch_desc),
                icon = I.Eye,
                checked = ps.watchInbox,
            ) { value ->
                prefs.update { it.copy(watchInbox = value) }
                audit.log("watcher", if (value) "on" else "off")
                if (value) WatchService.ensureRunning(context) else WatchService.stop(context)
            }
        }

        SectionLabel(stringResource(R.string.sec_device))
        Panel {
            FactRow(
                I.Server, stringResource(R.string.dev_server), pairing.host,
                action = stringResource(R.string.action_change), onAction = { onOverlay(Overlay.ChangeServer) },
            )
            Hairline(start = 58.dp)
            FactRow(I.Hash, stringResource(R.string.dev_id), pairing.deviceId.take(6) + "\u2026" + pairing.deviceId.takeLast(4), mono = true)
            Hairline(start = 58.dp)
            FactRow(
                I.Chip, stringResource(R.string.dev_key),
                stringResource(if (hardware) R.string.key_hardware else R.string.key_software),
                if (hardware) Tone.Ok else Tone.Muted,
            )
            Hairline(start = 58.dp)
            FactRow(I.Tag, stringResource(R.string.dev_version), version)
        }

        SectionLabel(stringResource(R.string.sec_security))
        Panel {
            NavRow(I.Shield, stringResource(R.string.sec_check_log), stringResource(R.string.sec_check_log_desc)) {
                onOverlay(Overlay.Security)
            }
        }

        SectionLabel(stringResource(R.string.sec_data))
        Panel {
            NavRow(I.Trash, stringResource(R.string.data_clear), stringResource(R.string.data_clear_desc)) { confirmClear = true }
            Hairline(start = 58.dp)
            NavRow(I.Power, stringResource(R.string.data_disconnect), tone = Tone.Bad) { confirmDisconnect = true }
        }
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
