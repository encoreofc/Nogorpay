package com.nogorpay.app.ui

import androidx.activity.compose.BackHandler
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.nogorpay.app.core.CURRENCY
import com.nogorpay.app.core.Money
import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import com.nogorpay.app.core.Diag
import com.nogorpay.app.core.Health
import com.nogorpay.app.core.Inbox
import com.nogorpay.app.core.Message
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.Permissions
import com.nogorpay.app.core.Prefs
import com.nogorpay.app.core.Problem
import com.nogorpay.app.core.Protocol
import com.nogorpay.app.core.Readiness
import com.nogorpay.app.core.SecureStore
import com.nogorpay.app.core.Server
import com.nogorpay.app.core.ServerStatus
import com.nogorpay.app.core.Snapshot
import com.nogorpay.app.core.WatchService
import com.nogorpay.app.core.formatAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class Tab { Overview, Activity, Inbox, Settings }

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
    var snap by remember { mutableStateOf(Snapshot(emptyList(), 0L, 0L, 0)) }
    var tick by remember { mutableIntStateOf(0) }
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

    // Every visit and every permission change: make sure the watcher runs and the inbox has been read.
    LaunchedEffect(refresh, readiness) {
        withContext(Dispatchers.IO) {
            WatchService.ensureRunning(context)
            Inbox.sync(context)
        }
        snap = withContext(Dispatchers.IO) { Health.snapshot(context) }
    }
    // Keeps the warnings honest while the screen stays open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            tick++
        }
    }
    LaunchedEffect(tick, version) {
        snap = withContext(Dispatchers.IO) { Health.snapshot(context) }
    }

    val tabs = listOf(
        stringResource(R.string.tab_overview),
        stringResource(R.string.tab_activity),
        stringResource(R.string.tab_inbox),
        stringResource(R.string.tab_settings),
    )

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            if (showSecurity) {
                BackHandler { showSecurity = false }
                SecurityScreen(store = store, onBack = { showSecurity = false })
            } else Crossfade(targetState = tab, animationSpec = tween(220), label = "tab") { shownTab -> when (shownTab) {
                Tab.Overview -> OverviewTab(
                    host = pairing.host,
                    readiness = readiness,
                    server = server,
                    pending = pending,
                    oldest = oldest,
                    lastVerified = messages.firstOrNull { it.state == Delivery.VERIFIED }?.updated,
                    messages = messages,
                    masked = ps.maskAmounts,
                    lockOff = !ps.lockEnabled,
                    onOpenSettings = { tab = Tab.Settings },
                    refused = refused,
                    snap = snap,
                    actions = actions,
                    onRetry = { refresh++ },
                    onRestartWatcher = {
                        WatchService.ensureRunning(context)
                        refresh++
                    },
                    onDismissMissed = {
                        Diag.ackMissed(context)
                        tick++
                    },
                    onReset = onReset,
                )
                Tab.Activity -> ActivityTab(messages, ps.maskAmounts)
                Tab.Inbox -> InboxTab(
                    readiness = readiness,
                    snap = snap,
                    masked = ps.maskAmounts,
                    onAllow = actions.requestInbox,
                    onChecked = { tick++ },
                )
                Tab.Settings -> SettingsTab(
                    pairing = pairing,
                    store = store,
                    ps = ps,
                    onSecurity = { showSecurity = true },
                    onReset = onReset,
                )
            } }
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
    messages: List<Message>,
    masked: Boolean,
    lockOff: Boolean,
    onOpenSettings: () -> Unit,
    refused: String?,
    snap: Snapshot,
    actions: SetupActions,
    onRetry: () -> Unit,
    onRestartWatcher: () -> Unit,
    onDismissMissed: () -> Unit,
    onReset: () -> Unit,
) {
    val c = LocalPalette.current
    val problem = server is ServerStatus.Problem
    // The permission rows below already show their own problems. These are the ones that need a sentence.
    val warnings = snap.problems.filter {
        it == Problem.WATCHER_STOPPED || it == Problem.LIVE_BLOCKED || it == Problem.INBOX_ERROR
    }
    val issues = readiness.remaining + (if (problem) 1 else 0) + (if (refused != null) 1 else 0) + warnings.size

    val days = remember(messages) { weekBars(messages) }
    val todayBar = days.last()
    val todayCount = remember(messages) {
        val from = startOfDay(System.currentTimeMillis())
        messages.count { it.state == Delivery.VERIFIED && it.smsTime >= from }
    }
    var showChecks by rememberSaveable { mutableStateOf(false) }
    var sel by rememberSaveable { mutableIntStateOf(6) }
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { go = true }
    val counted by animateFloatAsState(
        targetValue = if (go) todayBar.total.toFloat() else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "today",
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = c.muted,
            modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 16.dp),
        )
        StatusHero(
            ok = issues == 0,
            title = stringResource(if (issues == 0) R.string.hero_ok else R.string.hero_bad),
            subtitle = if (issues == 0) {
                lastVerified?.let { stringResource(R.string.hero_ok_last, relativeTime(it)) } ?: stringResource(R.string.hero_ok_none)
            } else {
                stringResource(R.string.hero_bad_sub, issues)
            },
            hint = if (issues == 0) stringResource(if (showChecks) R.string.checks_hide else R.string.checks_show) else null,
            onClick = if (issues == 0) ({ showChecks = !showChecks }) else null,
        )
        Spacer(Modifier.height(12.dp))
        if (lockOff) {
            Panel {
                Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.nudge_lock_t), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.nudge_lock_b), color = c.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.nudge_lock_a), color = c.ok, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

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

        if (warnings.isNotEmpty()) {
            Panel {
                warnings.forEachIndexed { index, warning ->
                    if (index > 0) Hairline()
                    when (warning) {
                        Problem.WATCHER_STOPPED -> WarningRow(
                            title = stringResource(R.string.prob_watcher),
                            body = stringResource(R.string.warn_watcher_body),
                            action = stringResource(R.string.action_restart),
                            onAction = onRestartWatcher,
                        )
                        Problem.LIVE_BLOCKED -> WarningRow(
                            title = stringResource(R.string.prob_live),
                            body = stringResource(R.string.warn_live_body, snap.missed),
                            action = stringResource(R.string.action_app_info),
                            onAction = actions.openAppInfo,
                            secondAction = stringResource(R.string.action_dismiss),
                            onSecondAction = onDismissMissed,
                        )
                        else -> WarningRow(
                            title = stringResource(R.string.prob_inbox_error),
                            body = stringResource(R.string.warn_inbox_error_body),
                            action = stringResource(R.string.action_retry),
                            onAction = onRetry,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        AnimatedVisibility(visible = issues > 0 || showChecks) { Column { Panel {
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
                stringResource(R.string.req_inbox),
                stringResource(if (readiness.inbox) R.string.status_allowed else R.string.status_required),
                if (readiness.inbox) Tone.Ok else Tone.Bad,
                if (readiness.inbox) null else stringResource(R.string.action_allow), actions.requestInbox,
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
            Spacer(Modifier.height(12.dp))
        } }
        if (!readiness.sms || !readiness.inbox) {
            Text(
                stringResource(R.string.setup_restricted),
                color = c.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = actions.openAppInfo) { Text(stringResource(R.string.action_app_info), color = c.ok) }
        }

        Panel {
            Column(Modifier.padding(vertical = 20.dp)) {
                Text(stringResource(R.string.label_today), color = c.muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                val figure = if (masked) "\u2022\u2022\u2022\u2022" else Money.format(BigDecimal.valueOf(counted.toDouble()))
                val fs = when {
                    figure.length <= 8 -> 48.sp
                    figure.length <= 10 -> 42.sp
                    figure.length <= 12 -> 34.sp
                    else -> 28.sp
                }
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.muted, fontWeight = FontWeight.Normal)) { append(CURRENCY) }
                        append(figure)
                    },
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = fs, lineHeight = fs * 1.15f),
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.today_count, todayCount) + (lastVerified?.let { " \u00B7 " + relativeTime(it) } ?: ""),
                    color = c.muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        val picked = days[sel.coerceIn(0, days.lastIndex)]
        Panel {
            Column(Modifier.padding(vertical = 20.dp)) {
                Text(stringResource(R.string.chart_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (masked) "$CURRENCY \u2022\u2022\u2022\u2022" else "$CURRENCY${Money.format(BigDecimal.valueOf(picked.total))}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.weight(1f),
                    )
                    Text(picked.full, color = c.muted, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                WeekChart(days, sel) { sel = it }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.chart_avg), color = c.muted, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.height(12.dp))

        val byWallet = days.flatMap { it.parts }
            .groupBy({ it.first }, { it.second })
            .map { (g, v) -> g to v.sum() }
            .sortedByDescending { it.second }
        val weekTotal = byWallet.sumOf { it.second }
        if (weekTotal > 0.0) {
            val enter = remember { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(visibleState = enter, enter = fadeIn(tween(350)) + expandVertically(tween(350))) { Panel {
                Column(Modifier.padding(vertical = 20.dp)) {
                    Text(stringResource(R.string.wallets_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    WalletBar(byWallet.map { it.first to (it.second / weekTotal).toFloat() })
                    Spacer(Modifier.height(8.dp))
                    byWallet.forEach { (g, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ProviderMark(g, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(Protocol.gatewayName(g), style = MaterialTheme.typography.bodyLarge)
                                Text("${(v / weekTotal * 100).toInt()}%", color = c.muted, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                if (masked) "$CURRENCY \u2022\u2022\u2022\u2022" else "$CURRENCY${Money.format(BigDecimal.valueOf(v))}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            } }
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
            Hairline()
            val watcherStopped = Problem.WATCHER_STOPPED in snap.problems
            InfoRow(
                stringResource(R.string.row_watcher),
                when {
                    !readiness.inbox -> stringResource(R.string.watcher_needs_inbox)
                    watcherStopped -> stringResource(R.string.watcher_stopped)
                    else -> stringResource(R.string.watcher_running)
                },
                when {
                    !readiness.inbox || watcherStopped -> Tone.Bad
                    else -> Tone.Ok
                },
            )
            Hairline()
            InfoRow(
                stringResource(R.string.row_last_live),
                if (snap.liveAt == 0L) stringResource(R.string.never) else relativeTime(snap.liveAt),
            )
            Hairline()
            InfoRow(
                stringResource(R.string.row_inbox_checked),
                if (snap.checkedAt == 0L) stringResource(R.string.never) else relativeTime(snap.checkedAt),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ActivityTab(messages: List<Message>, masked: Boolean) {
    val c = LocalPalette.current
    val context = LocalContext.current
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Long?>(null) }
    val shown = remember(messages, filter) {
        when (filter) {
            1 -> messages.filter { it.state == Delivery.VERIFIED }
            2 -> messages.filter { it.state == Delivery.PENDING || it.state == Delivery.AWAITING }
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)) {
        item {
            Text(stringResource(R.string.tab_activity), style = MaterialTheme.typography.headlineMedium)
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
        shown.groupBy { dayLabel(context, it.smsTime) }.forEach { (day, list) ->
            item(key = "h$day") { SectionLabel(day) }
            items(list, key = { it.id }) { message ->
                MessageRow(message, masked, expanded = open == message.id) {
                    open = if (open == message.id) null else message.id
                }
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
        Delivery.AWAITING -> stringResource(R.string.state_awaiting) to Tone.Muted
        Delivery.NO_MATCH -> stringResource(R.string.state_no_match) to Tone.Warn
        Delivery.DUPLICATE -> stringResource(R.string.state_duplicate) to Tone.Muted
        Delivery.REJECTED -> stringResource(R.string.state_rejected) to Tone.Bad
    }
    Column(Modifier.fillMaxWidth().softClick(pressedScale = 1f, onClick = onToggle)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ProviderMark(message.gateway)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(formatAmount(message.amount, masked), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Protocol.gatewayName(message.gateway)} \u00B7 ${formatTime(message.smsTime)}",
                    color = c.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(6.dp))
                StatusChip(label, tone)
            }
        }
        if (expanded) {
            Column(Modifier.padding(start = 54.dp, bottom = 12.dp)) {
                message.trxId?.let { Detail(stringResource(R.string.detail_trx), it, mono = true) }
                message.party?.let { Detail(stringResource(R.string.detail_from), it, mono = true) }
                if (message.attempts > 0) Detail(stringResource(R.string.detail_attempts), message.attempts.toString())
            }
        }
        Hairline(Modifier.padding(start = 54.dp))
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

@Composable
private fun WarningRow(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    secondAction: String? = null,
    onSecondAction: () -> Unit = {},
) {
    val c = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(title, color = c.bad)
        Spacer(Modifier.height(4.dp))
        Text(body, color = c.muted, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onAction) { Text(action, color = c.ok) }
            if (secondAction != null) TextButton(onClick = onSecondAction) { Text(secondAction, color = c.muted) }
        }
    }
}

private fun startOfDay(ms: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = ms
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

/** The last seven days of verified money, split by wallet. Oldest first, today last. */
private fun weekBars(messages: List<Message>): List<DayBar> {
    val cal = Calendar.getInstance()
    val today = startOfDay(System.currentTimeMillis())
    return (6 downTo 0).map { back ->
        cal.timeInMillis = today
        cal.add(Calendar.DAY_OF_YEAR, -back)
        val from = cal.timeInMillis
        val label = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault()) ?: ""
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val to = cal.timeInMillis
        val parts = messages
            .filter { it.state == Delivery.VERIFIED && it.smsTime >= from && it.smsTime < to }
            .groupBy { it.gateway }
            .map { (g, list) -> g to list.sumOf { it.amount?.toBigDecimalOrNull()?.toDouble() ?: 0.0 } }
        DayBar(label, SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(from)), parts, back == 0)
    }
}

private fun formatTime(ms: Long): String =
    java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, Locale.getDefault()).format(Date(ms))

private fun dayLabel(context: Context, ms: Long): String {
    val diff = Math.round((startOfDay(System.currentTimeMillis()) - startOfDay(ms)) / 86_400_000.0).toInt()
    return when (diff) {
        0 -> context.getString(R.string.day_today)
        1 -> context.getString(R.string.day_yesterday)
        else -> DateUtils.formatDateTime(context, ms, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
    }
}
