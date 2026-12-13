package com.nogorpay.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nogorpay.app.R
import com.nogorpay.app.core.Permissions
import com.nogorpay.app.core.Prefs

/** First run after pairing: what the phone must allow. */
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
        ScreenTitle(stringResource(R.string.setup_title))
        val doneCount = listOf(readiness.sms, readiness.inbox, readiness.battery, readiness.autoTime).count { it }
        val frac by animateFloatAsState(doneCount / 4f, tween(500, easing = FastOutSlowInEasing), label = "setup")
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(50)).background(c.surface2)) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(50)).background(c.accent))
            }
            Spacer(Modifier.width(12.dp))
            Text("$doneCount/4", color = c.muted, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(20.dp))

        Panel {
            Requirement(
                I.Sms, stringResource(R.string.req_sms), stringResource(R.string.req_sms_why),
                done = readiness.sms, action = stringResource(R.string.action_allow), onAction = actions.requestSms,
            )
            Hairline(start = 74.dp)
            Requirement(
                I.Inbox, stringResource(R.string.req_inbox), stringResource(R.string.req_inbox_why),
                done = readiness.inbox, action = stringResource(R.string.action_allow), onAction = actions.requestInbox,
            )
            Hairline(start = 74.dp)
            Requirement(
                I.Battery, stringResource(R.string.req_battery), stringResource(R.string.req_battery_why),
                done = readiness.battery, action = stringResource(R.string.action_open_settings), onAction = actions.openBattery,
            )
            Hairline(start = 74.dp)
            Requirement(
                I.Clock, stringResource(R.string.req_time), stringResource(R.string.req_time_why),
                done = readiness.autoTime, action = stringResource(R.string.action_open_settings), onAction = actions.openTime,
            )
            Hairline(start = 74.dp)
            Requirement(
                I.Bell, stringResource(R.string.req_notif), stringResource(R.string.req_notif_why),
                done = readiness.notifications, action = stringResource(R.string.action_allow), onAction = actions.requestNotifications,
            )
        }

        if (!readiness.sms || !readiness.inbox) {
            Panel(modifier = Modifier.padding(top = 12.dp)) {
                FactRow(
                    I.Shield, stringResource(R.string.restricted_title), stringResource(R.string.restricted_hint), Tone.Muted,
                    action = stringResource(R.string.action_app_info), onAction = actions.openAppInfo,
                )
            }
        }

        if (brandStep) {
            Panel(modifier = Modifier.padding(top = 12.dp)) {
                Text(
                    stringResource(R.string.setup_brand_body),
                    color = c.muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                )
                ToggleRow(
                    title = stringResource(R.string.setup_brand_confirm),
                    checked = ps.oemConfirmed,
                ) { value -> prefs.update { it.copy(oemConfirmed = value) } }
            }
        }

        Spacer(Modifier.height(24.dp))
        PrimaryButton(stringResource(R.string.setup_continue), enabled = readiness.ready) { finish() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            TextAction(stringResource(R.string.setup_later), color = c.muted) { finish() }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Requirement(icon: ImageVector, title: String, why: String, done: Boolean, action: String, onAction: () -> Unit) {
    val c = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, if (done) Tone.Ok else Tone.Muted)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(why, color = c.muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(10.dp))
        if (done) CheckDot(true) else ActionPill(action, Tone.Ok, onAction)
    }
}
