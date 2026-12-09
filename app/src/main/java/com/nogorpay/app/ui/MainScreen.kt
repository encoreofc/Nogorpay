package com.nogorpay.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nogorpay.app.R
import com.nogorpay.app.core.Delivery
import com.nogorpay.app.core.DeliveryWorker
import com.nogorpay.app.core.Message
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.Permissions
import com.nogorpay.app.core.Prefs
import com.nogorpay.app.core.Protocol
import com.nogorpay.app.core.Readiness
import com.nogorpay.app.core.SecureStore
import com.nogorpay.app.core.Server
import com.nogorpay.app.core.ServerStatus
import com.nogorpay.app.core.formatAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Tab { Overview, Activity, Settings }

private const val STALE_MS = 10 * 60 * 1000L

@Composable
fun MainScreen(pairing: Pairing, store: SecureStore, onReset: () -> Unit) {
    val context = LocalContext.current
    val outbox = remember { Outbox.get(context) }
    val prefs = remember { Prefs.get(context) }
    val ps by prefs.state.collectAsState()
    val version by outbox.version.collectAsState()

    var tab by rememberSaveable { mutableStateOf(Tab.Overview) }
    var showSecurity by rememberSaveable { mutableStateOf(false) }
    var readiness by remember { mutableStateOf(Permissions.read(context)) }
    var server by remember { mutableStateOf<ServerStatus>(ServerStatus.Unknown) }
    var refresh by remember { mutableIntStateOf(0) }
    var messages by remember { mutableStateOf(emptyList<Message>()) }
    var pending by remember { mutableIntStateOf(0) }
    var oldest by remember { mutableStateOf<Long?>(null) }
    var refused by remember { mutableStateOf(store.authFailure()) }
    val actions = rememberSetupActions { readiness = Permissions.read(context) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        readiness = Permissions.read(context)
        refresh++
        DeliveryWorker.schedule(context)
        DeliveryWorker.sendNow(context)
    }
    LaunchedEffect(version) {
        val (list, count, since) = withContext(Dispatchers.IO) {
            Triple(outbox.recent(300), outbox.pendingCount(), outbox.oldestPendingSince())
        }
        messages = list
        pending = count
        oldest = since
        refused = store.authFailure()
    }
    LaunchedEffect(refresh) {
        server = ServerStatus.Checking
        val code = withContext(Dispatchers.IO) { Server.check(context, pairing) }
        val now = System.currentTimeMillis()
        server = if (code == null) ServerStatus.Online(now) else ServerStatus.Problem(code, now)
        refused = store.authFailure()
    }

    val tabs = listOf(
        stringResource(R.string.tab_overview),
        stringResource(R.string.tab_activity),
        stringResource(R.string.tab_settings),
    )

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            if (showSecurity) {
                BackHandler { showSecurity = false }
                SecurityScreen(store = store, onBack = { showSecurity = false })
            } else when (tab) {
                Tab.Overview -> OverviewTab(
                    host = pairing.host,
                    readiness = readiness,
                    server = server,
                    pending = pending,
                    oldest = oldest,
                    lastVerified = messages.firstOrNull { it.state == Delivery.VERIFIED }?.updated,
                    refused = refused,
                    actions = actions,
                    onRetry = { refresh++ },
                    onReset = onReset,
                )
                Tab.Activity -> ActivityTab(messages, ps.maskAmounts)
                Tab.Settings -> SettingsTab(
                    pairing = pairing,
                    store = store,
                    ps = ps,
                    onSecurity = { showSecurity = true },
                    onReset = onReset,
                )
            }
        }
        if (!showSecurity) TabBar(tabs, tab.ordinal) { tab = Tab.entries[it] }
    }
}

@Composable
private fun OverviewTab(
    host: String,
    readiness: Readiness,
    server: ServerStatus,
    pending: Int,
    oldest: Long?,
    lastVerified: Long?,
    refused: String?,
    actions: SetupActions,
    onRetry: () -> Unit,
    onReset: () -> Unit,
) {
    val c = LocalPalette.current
    val problem = server is ServerStatus.Problem
    val issues = readiness.remaining + (if (problem) 1 else 0) + (if (refused != null) 1 else 0)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
        Text(host, color = c.muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        Text(
            if (issues == 0) stringResource(R.string.overview_ready) else stringResource(R.string.overview_attention, issues),
            color = if (issues == 0) c.ok else c.bad,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(12.dp))

        if (refused != null) {
            Panel {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(stringResource(R.string.revoked_title), color = c.bad)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.revoked_body), color = c.muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(stringResource(R.string.revoked_action)) { onReset() }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Panel {
            when (server) {
                is ServerStatus.Online -> InfoRow(stringResource(R.string.row_server), stringResource(R.string.server_connected), Tone.Ok)
                is ServerStatus.Problem -> InfoRow(
                    stringResource(R.string.row_server), errorText(server.code), Tone.Bad,
                    stringResource(R.string.action_retry), onRetry,
                )
                else -> InfoRow(stringResource(R.string.row_server), stringResource(R.string.server_checking), Tone.Muted)
            }
            Hairline()
            InfoRow(
                stringResource(R.string.req_sms),
                stringResource(if (readiness.sms) R.string.status_allowed else R.string.status_required),
                if (readiness.sms) Tone.Ok else Tone.Bad,
                if (readiness.sms) null else stringResource(R.string.action_allow), actions.requestSms,
            )
            Hairline()
            InfoRow(
                stringResource(R.string.req_battery),
                stringResource(if (readiness.battery) R.string.status_unrestricted else R.string.status_delayed),
                if (readiness.battery) Tone.Ok else Tone.Bad,
                if (readiness.battery) null else stringResource(R.string.action_open_settings), actions.openBattery,
            )
            Hairline()
            InfoRow(
                stringResource(R.string.req_time),
                stringResource(if (readiness.autoTime) R.string.status_automatic else R.string.status_manual),
                if (readiness.autoTime) Tone.Ok else Tone.Bad,
                if (readiness.autoTime) null else stringResource(R.string.action_open_settings), actions.openTime,
            )
            Hairline()
            InfoRow(
                stringResource(R.string.req_notif),
                stringResource(if (readiness.notifications) R.string.status_allowed else R.string.status_off),
                if (readiness.notifications) Tone.Ok else Tone.Muted,
                if (readiness.notifications) null else stringResource(R.string.action_allow), actions.requestNotifications,
            )
        }
        if (!readiness.sms) {
            Text(
                stringResource(R.string.setup_restricted),
                color = c.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = actions.openAppInfo) { Text(stringResource(R.string.action_app_info), color = c.ok) }
        }

        SectionLabel(stringResource(R.string.sec_delivery))
        Panel {
            val stale = oldest != null && System.currentTimeMillis() - oldest > STALE_MS
            InfoRow(
                stringResource(R.string.row_queue),
                if (pending == 0) stringResource(R.string.queue_none)
                else stringResource(R.string.queue_count, pending, relativeTime(oldest ?: System.currentTimeMillis())),
                if (stale) Tone.Bad else Tone.Normal,
            )
            Hairline()
            InfoRow(
                stringResource(R.string.row_last_verified),
                if (lastVerified == null) stringResource(R.string.none_yet) else relativeTime(lastVerified),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ActivityTab(messages: List<Message>, masked: Boolean) {
    val c = LocalPalette.current
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Long?>(null) }
    val shown = remember(messages, filter) {
        when (filter) {
            1 -> messages.filter { it.state == Delivery.VERIFIED }
            2 -> messages.filter { it.state == Delivery.PENDING }
            3 -> messages.filter { it.state == Delivery.NO_MATCH || it.state == Delivery.REJECTED }
            else -> messages
        }
    }
    val options = listOf(
        stringResource(R.string.filter_all),
        stringResource(R.string.filter_verified),
        stringResource(R.string.filter_waiting),
        stringResource(R.string.filter_issues),
    )

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)) {
        item {
            Text(stringResource(R.string.tab_activity), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Segmented(options, filter) { filter = it }
            Spacer(Modifier.height(8.dp))
            if (shown.isEmpty()) {
                Text(
                    stringResource(R.string.activity_empty),
                    color = c.muted,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
        items(shown, key = { it.id }) { message ->
            MessageRow(message, masked, expanded = open == message.id) {
                open = if (open == message.id) null else message.id
            }
        }
    }
}

@Composable
private fun MessageRow(message: Message, masked: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val c = LocalPalette.current
    val (label, tone) = when (message.state) {
        Delivery.PENDING -> stringResource(R.string.state_pending) to Tone.Muted
        Delivery.VERIFIED -> stringResource(R.string.state_verified) to Tone.Ok
        Delivery.NO_MATCH -> stringResource(R.string.state_no_match) to Tone.Muted
        Delivery.DUPLICATE -> stringResource(R.string.state_duplicate) to Tone.Muted
        Delivery.REJECTED -> stringResource(R.string.state_rejected) to Tone.Bad
    }
    Column(Modifier.fillMaxWidth().clickable(onClick = onToggle)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(formatAmount(message.amount, masked), fontFamily = FontFamily.Monospace)
                Text(
                    "${Protocol.gatewayName(message.gateway)} \u00B7 ${formatDateTime(message.smsTime)}",
                    color = c.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(label, color = toneColor(tone), style = MaterialTheme.typography.bodySmall)
        }
        if (expanded) {
            Column(Modifier.padding(bottom = 12.dp)) {
                message.trxId?.let { Detail(stringResource(R.string.detail_trx), it, mono = true) }
                message.party?.let { Detail(stringResource(R.string.detail_from), it, mono = true) }
                if (message.attempts > 0) Detail(stringResource(R.string.detail_attempts), message.attempts.toString())
            }
        }
        Hairline()
    }
}

@Composable
private fun Detail(label: String, value: String, mono: Boolean = false) {
    val c = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        )
    }
}
