package com.nogorpay.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nogorpay.app.R
import com.nogorpay.app.core.Permissions
import com.nogorpay.app.core.Prefs

/** First run after pairing: what the phone must allow, and why. */
@Composable
fun SetupScreen() {
    val c = LocalPalette.current
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val ps by prefs.state.collectAsState()
    var readiness by remember { mutableStateOf(Permissions.read(context)) }
    val actions = rememberSetupActions { readiness = Permissions.read(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { readiness = Permissions.read(context) }
    val brandStep = remember { needsBrandStep() }
    val finish = { prefs.update { it.copy(setupSeen = true) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.setup_body), color = c.muted)
        Spacer(Modifier.height(16.dp))

        Panel {
            Requirement(
                stringResource(R.string.req_sms), stringResource(R.string.req_sms_why),
                done = readiness.sms, optional = false, action = stringResource(R.string.action_allow), onAction = actions.requestSms,
            )
            Hairline()
            Requirement(
                stringResource(R.string.req_inbox), stringResource(R.string.req_inbox_why),
                done = readiness.inbox, optional = false, action = stringResource(R.string.action_allow), onAction = actions.requestInbox,
            )
            Hairline()
            Requirement(
                stringResource(R.string.req_battery), stringResource(R.string.req_battery_why),
                done = readiness.battery, optional = false, action = stringResource(R.string.action_open_settings), onAction = actions.openBattery,
            )
            Hairline()
            Requirement(
                stringResource(R.string.req_time), stringResource(R.string.req_time_why),
                done = readiness.autoTime, optional = false, action = stringResource(R.string.action_open_settings), onAction = actions.openTime,
            )
            Hairline()
            Requirement(
                stringResource(R.string.req_notif), stringResource(R.string.req_notif_why),
                done = readiness.notifications, optional = true, action = stringResource(R.string.action_allow), onAction = actions.requestNotifications,
            )
        }

        if (!readiness.sms || !readiness.inbox) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.setup_restricted), color = c.muted, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = actions.openAppInfo) { Text(stringResource(R.string.action_app_info), color = c.ok) }
        }

        if (brandStep) {
            SectionLabel(stringResource(R.string.setup_brand_title))
            Panel {
                Text(
                    stringResource(R.string.setup_brand_body),
                    color = c.muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
                ToggleRow(
                    title = stringResource(R.string.setup_brand_confirm),
                    description = "",
                    checked = ps.oemConfirmed,
                ) { value -> prefs.update { it.copy(oemConfirmed = value) } }
            }
        }

        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.setup_continue), enabled = readiness.ready) { finish() }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { finish() }) { Text(stringResource(R.string.setup_later), color = c.muted) }
        }
        Text(stringResource(R.string.setup_lock_hint), color = c.muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Requirement(title: String, why: String, done: Boolean, optional: Boolean, action: String, onAction: () -> Unit) {
    val c = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f))
            val (label, color) = when {
                done -> stringResource(R.string.status_on) to c.ok
                optional -> stringResource(R.string.status_off) to c.muted
                else -> stringResource(R.string.status_required) to c.bad
            }
            Text(label, color = color, style = MaterialTheme.typography.labelMedium)
        }
        Text(why, color = c.muted, style = MaterialTheme.typography.bodySmall)
        if (!done) TextButton(onClick = onAction) { Text(action, color = c.ok) }
    }
}
