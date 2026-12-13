package com.nogorpay.app.ui

import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nogorpay.app.R
import com.nogorpay.app.core.CURRENCY
import com.nogorpay.app.core.Delivery
import com.nogorpay.app.core.DeliveryWorker
import com.nogorpay.app.core.Diag
import com.nogorpay.app.core.Health
import com.nogorpay.app.core.Inbox
import com.nogorpay.app.core.Message
import com.nogorpay.app.core.Money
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val STALE_MS = 10 * 60 * 1000L

/** A full-screen step laid over the tabs. The tab bar is hidden while one is open. */
sealed interface Overlay {
    data object None : Overlay
    data object Security : Overlay

    /** Pair again, with a new server address or after the server refused this phone. History stays. */
    data object ChangeServer : Overlay

    /** Make or replace the PIN. [then] runs once the new PIN is saved. */
    class PinSetup(val then: () -> Unit) : Overlay

    /** Ask for the current PIN before [then] runs. */
    class Gate(val then: () -> Unit) : Overlay
}

@Composable
fun MainScreen(pairing: Pairing, store: SecureStore, onReset: () -> Unit, onRepaired: (Pairing) -> Unit) {
    val c = LocalPalette.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val outbox = remember { Outbox.get(context) }
    val prefs = remember { Prefs.get(context) }
    val ps by prefs.state.collectAsState()
    val version by outbox.version.collectAsState()
    val pager = rememberPagerState(pageCount = { 4 })

    var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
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

    BackHandler(enabled = overlay !is Overlay.None) { overlay = Overlay.None }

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
    LaunchedEffect(refresh, pairing) {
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

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // All four tabs stay composed, so switching never rebuilds a screen or loses its scroll position,
            // and the slide between them is the pager's own, driven by the finger or the tap.
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 3,
            ) { page ->
                when (page) {
                    0 -> OverviewTab(
                        readiness = readiness,
                        server = server,
                        pending = pending,
                        oldest = oldest,
                        lastVerified = messages.firstOrNull { it.state == Delivery.VERIFIED }?.updated,
                        messages = messages,
                        masked = ps.maskAmounts,
                        lockOff = !ps.lockEnabled,
                        onOpenSettings = { scope.launch { pager.animateScrollToPage(3) } },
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
                        onReconnect = { overlay = Overlay.ChangeServer },
                    )
                    1 -> ActivityTab(messages, ps.maskAmounts)
                    2 -> InboxTab(
                        readiness = readiness,
                        snap = snap,
                        masked = ps.maskAmounts,
                        onAllow = actions.requestInbox,
                        onChecked = { tick++ },
                    )
                    else -> SettingsTab(
                        pairing = pairing,
                        store = store,
                        ps = ps,
                        onOverlay = { overlay = it },
                        onReset = onReset,
                    )
                }
            }
            TabBar(tabs, position = { pager.currentPage + pager.currentPageOffsetFraction }) { index ->
                if (index != pager.currentPage) {
                    haptics.tick()
                    scope.launch { pager.animateScrollToPage(index) }
                }
            }
        }

        AnimatedContent(
            targetState = overlay,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "overlay",
        ) { shown ->
            if (shown is Overlay.None) {
                Spacer(Modifier.size(0.dp))
            } else {
                // The pointer handler keeps touches from reaching the tabs underneath.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(c.bg)
                        .pointerInput(Unit) { detectTapGestures { } },
                ) {
                    when (shown) {
                        is Overlay.Security -> SecurityScreen(store = store, onBack = { overlay = Overlay.None })
                        is Overlay.ChangeServer -> PairScreen(
                            changing = true,
                            onBack = { overlay = Overlay.None },
                            onPaired = { paired ->
                                overlay = Overlay.None
                                onRepaired(paired)
                            },
                        )
                        is Overlay.PinSetup -> PinSetupScreen(
                            onCancel = { overlay = Overlay.None },
                            onDone = {
                                overlay = Overlay.None
                                shown.then()
                            },
                        )
                        is Overlay.Gate -> PinEntryScreen(
                            title = stringResource(R.string.pin_enter),
                            biometric = ps.pinBiometric,
                            onCancel = { overlay = Overlay.None },
                            onSuccess = {
                                overlay = Overlay.None
                                shown.then()
                            },
                        )
                        else -> Unit
                    }
                }
            }
        }
    }
}

// ───────────────────────────── overview ─────────────────────────────

@Composable
private fun OverviewTab(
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
    onReconnect: () -> Unit,
) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val serverProblem = server is ServerStatus.Problem
    val watcherStopped = Problem.WATCHER_STOPPED in snap.problems
    val liveBlocked = Problem.LIVE_BLOCKED in snap.problems
    val inboxError = Problem.INBOX_ERROR in snap.problems
    val issues = readiness.remaining + (if (serverProblem) 1 else 0) + (if (refused != null) 1 else 0) +
        listOf(watcherStopped, liveBlocked, inboxError).count { it }
    val ok = issues == 0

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
        HeroCard(
            ok = ok,
            title = stringResource(if (ok) R.string.hero_ok else R.string.hero_bad),
            subtitle = if (ok) {
                lastVerified?.let { stringResource(R.string.hero_ok_last, relativeTime(it)) }
                    ?: stringResource(R.string.hero_ok_none)
            } else {
                stringResource(R.string.hero_bad_sub, issues)
            },
            pill = if (ok) stringResource(R.string.checks_ok) else null,
            expanded = showChecks,
            onPill = { showChecks = !showChecks },
        )
        Spacer(Modifier.height(12.dp))

        if (refused != null) {
            Panel(tint = c.badContainer) {
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), verticalAlignment = Alignment.Top) {
                    IconBadge(I.Alert, Tone.Bad)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.revoked_title), style = MaterialTheme.typography.titleMedium, color = c.onBadContainer)
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(R.string.revoked_body), style = MaterialTheme.typography.bodyMedium, color = c.onBadContainer.copy(alpha = 0.85f))
                    }
                }
                PrimaryButton(
                    stringResource(R.string.revoked_action),
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    onClick = onReconnect,
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        if (lockOff) {
            Panel {
                FactRow(
                    icon = I.Lock,
                    label = stringResource(R.string.set_lock),
                    value = stringResource(R.string.status_off),
                    tone = Tone.Warn,
                    action = stringResource(R.string.nudge_lock_a),
                    onAction = onOpenSettings,
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        AnimatedVisibility(
            visible = !ok || showChecks,
            enter = fadeIn(tween(220)) + expandVertically(tween(280, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(240, easing = FastOutSlowInEasing)),
        ) {
            Column {
                Panel {
                    CardHeader(I.Pulse, stringResource(R.string.sec_checks)) {
                        StatusChip(
                            if (ok) stringResource(R.string.check_pass) else stringResource(R.string.check_to_fix, issues),
                            if (ok) Tone.Ok else Tone.Bad,
                        )
                    }
                    when (server) {
                        is ServerStatus.Online -> FactRow(I.Server, stringResource(R.string.row_server), stringResource(R.string.server_connected), Tone.Ok)
                        is ServerStatus.Problem -> FactRow(
                            I.Server, stringResource(R.string.row_server), errorText(server.code), Tone.Bad,
                            action = stringResource(R.string.action_retry), onAction = onRetry,
                        )
                        else -> FactRow(I.Server, stringResource(R.string.row_server), stringResource(R.string.server_checking), Tone.Muted)
                    }
                    Hairline(start = 58.dp)
                    FactRow(
                        I.Sms, stringResource(R.string.req_sms),
                        stringResource(if (readiness.sms) R.string.status_allowed else R.string.status_required),
                        if (readiness.sms) Tone.Ok else Tone.Bad,
                        action = if (readiness.sms) null else stringResource(R.string.action_allow), onAction = actions.requestSms,
                    )
                    Hairline(start = 58.dp)
                    FactRow(
                        I.Inbox, stringResource(R.string.req_inbox),
                        stringResource(if (readiness.inbox) R.string.status_allowed else R.string.status_required),
                        if (readiness.inbox) Tone.Ok else Tone.Bad,
                        action = if (readiness.inbox) null else stringResource(R.string.action_allow), onAction = actions.requestInbox,
                    )
                    Hairline(start = 58.dp)
                    FactRow(
                        I.Eye, stringResource(R.string.row_watcher),
                        when {
                            !readiness.inbox -> stringResource(R.string.watcher_needs_inbox)
                            watcherStopped -> stringResource(R.string.watcher_stopped)
                            else -> stringResource(R.string.watcher_running)
                        },
                        if (!readiness.inbox || watcherStopped) Tone.Bad else Tone.Ok,
                        action = if (watcherStopped) stringResource(R.string.action_restart) else null, onAction = onRestartWatcher,
                    )
                    Hairline(start = 58.dp)
                    FactRow(
                        I.Battery, stringResource(R.string.req_battery),
                        stringResource(if (readiness.battery) R.string.status_unrestricted else R.string.status_delayed),
                        if (readiness.battery) Tone.Ok else Tone.Bad,
                        action = if (readiness.battery) null else stringResource(R.string.action_open_settings), onAction = actions.openBattery,
                    )
                    Hairline(start = 58.dp)
                    FactRow(
                        I.Clock, stringResource(R.string.req_time),
                        stringResource(if (readiness.autoTime) R.string.status_automatic else R.string.status_manual),
                        if (readiness.autoTime) Tone.Ok else Tone.Bad,
                        action = if (readiness.autoTime) null else stringResource(R.string.action_open_settings), onAction = actions.openTime,
                    )
                    Hairline(start = 58.dp)
                    FactRow(
                        I.Bell, stringResource(R.string.req_notif),
                        stringResource(if (readiness.notifications) R.string.status_allowed else R.string.status_off),
                        if (readiness.notifications) Tone.Ok else Tone.Muted,
                        action = if (readiness.notifications) null else stringResource(R.string.action_allow), onAction = actions.requestNotifications,
                    )
                    if (liveBlocked) {
                        Hairline(start = 58.dp)
                        FactRow(
                            I.Sms, stringResource(R.string.row_live),
                            stringResource(R.string.live_blocked, snap.missed), Tone.Bad,
                            action = stringResource(R.string.action_app_info), onAction = actions.openAppInfo,
                            secondAction = stringResource(R.string.action_dismiss), onSecondAction = onDismissMissed,
                        )
                    }
                    if (inboxError) {
                        Hairline(start = 58.dp)
                        FactRow(
                            I.Inbox, stringResource(R.string.row_inbox_read),
                            stringResource(R.string.inbox_read_error), Tone.Bad,
                            action = stringResource(R.string.action_retry), onAction = onRetry,
                        )
                    }
                    if (!readiness.sms || !readiness.inbox) {
                        Hairline(start = 58.dp)
                        FactRow(
                            I.Shield, stringResource(R.string.restricted_title), stringResource(R.string.restricted_hint), Tone.Muted,
                            action = stringResource(R.string.action_app_info), onAction = actions.openAppInfo,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        Panel {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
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
                if (todayCount > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.today_count, todayCount),
                        color = c.muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        val picked = days[sel.coerceIn(0, days.lastIndex)]
        Panel {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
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
                WeekChart(days, sel) {
                    haptics.tick()
                    sel = it
                }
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
            AnimatedVisibility(visibleState = enter, enter = fadeIn(tween(350)) + expandVertically(tween(350))) {
                Column {
                    Panel {
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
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
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        Panel {
            CardHeader(I.Send, stringResource(R.string.sec_delivery))
            val stale = oldest != null && System.currentTimeMillis() - oldest > STALE_MS
            FactRow(
                I.Send, stringResource(R.string.row_queue),
                if (pending == 0) stringResource(R.string.queue_none)
                else stringResource(R.string.queue_count, pending, relativeTime(oldest ?: System.currentTimeMillis())),
                if (stale) Tone.Bad else Tone.Normal,
            )
            Hairline(start = 58.dp)
            FactRow(
                I.CircleCheck, stringResource(R.string.row_last_verified),
                if (lastVerified == null) stringResource(R.string.none_yet) else relativeTime(lastVerified),
            )
            Hairline(start = 58.dp)
            FactRow(
                I.Sms, stringResource(R.string.row_last_live),
                if (snap.liveAt == 0L) stringResource(R.string.never) else relativeTime(snap.liveAt),
            )
            Hairline(start = 58.dp)
            FactRow(
                I.Inbox, stringResource(R.string.row_inbox_checked),
                if (snap.checkedAt == 0L) stringResource(R.string.never) else relativeTime(snap.checkedAt),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * The answer, one wide card: the word, one line under it, and the drawn mark inside a ring of dial ticks.
 * The ring closes and the tick (or the bar and dot) writes itself in once, when the answer first arrives.
 */
@Composable
private fun HeroCard(ok: Boolean, title: String, subtitle: String, pill: String?, expanded: Boolean, onPill: () -> Unit) {
    val c = LocalPalette.current
    val container by animateColorAsState(if (ok) c.accentContainer else c.badContainer, tween(450), label = "hero-bg")
    val onContainer by animateColorAsState(if (ok) c.onAccentContainer else c.onBadContainer, tween(450), label = "hero-fg")
    val tone by animateColorAsState(if (ok) c.accent else c.bad, tween(450), label = "hero-tone")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(container)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, top = 20.dp, bottom = 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
                    color = onContainer,
                    maxLines = 2,
                )
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = onContainer.copy(alpha = 0.8f), maxLines = 2)
                if (pill != null) {
                    Spacer(Modifier.height(8.dp))
                    HeroPill(pill, expanded, onContainer, onPill)
                }
            }
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                DialTicks(tone)
                HeroMark(ok, 76.dp)
            }
        }
    }
}

@Composable
private fun HeroPill(text: String, expanded: Boolean, fg: Color, onClick: () -> Unit) {
    val rotation = animateFloatAsState(if (expanded) 90f else 0f, tween(250, easing = FastOutSlowInEasing), label = "pill-chevron")
    Row(
        Modifier
            .softClick(role = Role.Button, pressedScale = 0.96f, shape = RoundedCornerShape(50), onClick = onClick)
            .background(fg.copy(alpha = 0.12f))
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Box(Modifier.graphicsLayer { rotationZ = rotation.value }) { Ico(I.Chevron, fg, 16.dp) }
    }
}

// ───────────────────────────── activity ─────────────────────────────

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
    val groups = remember(shown) { shown.groupBy { dayLabel(context, it.smsTime) }.toList() }
    val options = listOf(
        stringResource(R.string.filter_all),
        stringResource(R.string.filter_verified),
        stringResource(R.string.filter_waiting),
        stringResource(R.string.filter_issues),
    )

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp)) {
        item(key = "head") {
            ScreenTitle(stringResource(R.string.tab_activity))
            Segmented(options, filter) { filter = it }
            if (shown.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Ico(I.Send, c.muted.copy(alpha = 0.6f), 40.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.activity_empty),
                        color = c.muted,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        groups.forEach { (day, list) ->
            item(key = "h$day") { SectionLabel(day) }
            itemsIndexed(list, key = { _, message -> message.id }) { index, message ->
                MessageRow(
                    message = message,
                    masked = masked,
                    expanded = open == message.id,
                    first = index == 0,
                    last = index == list.lastIndex,
                ) { open = if (open == message.id) null else message.id }
            }
        }
    }
}

@Composable
private fun MessageRow(message: Message, masked: Boolean, expanded: Boolean, first: Boolean, last: Boolean, onToggle: () -> Unit) {
    val c = LocalPalette.current
    val (label, tone) = when (message.state) {
        Delivery.PENDING -> stringResource(R.string.state_pending) to Tone.Muted
        Delivery.VERIFIED -> stringResource(R.string.state_verified) to Tone.Ok
        Delivery.AWAITING -> stringResource(R.string.state_awaiting) to Tone.Muted
        Delivery.NO_MATCH -> stringResource(R.string.state_no_match) to Tone.Warn
        Delivery.DUPLICATE -> stringResource(R.string.state_duplicate) to Tone.Muted
        Delivery.REJECTED -> stringResource(R.string.state_rejected) to Tone.Bad
    }
    GroupedRow(first = first, last = last) {
        Column(Modifier.animateContentSize(tween(220, easing = FastOutSlowInEasing))) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .softClick(pressedScale = 1f, onClick = onToggle)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProviderMark(message.gateway)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(formatAmount(message.amount, masked), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${Protocol.gatewayName(message.gateway)} \u00B7 ${formatTime(message.smsTime)}",
                        color = c.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusChip(label, tone)
            }
            if (expanded) {
                Column(Modifier.padding(start = 74.dp, end = 20.dp, bottom = 14.dp)) {
                    message.trxId?.let { Detail(stringResource(R.string.detail_trx), it, mono = true) }
                    message.party?.let { Detail(stringResource(R.string.detail_from), it, mono = true) }
                    if (message.attempts > 0) Detail(stringResource(R.string.detail_attempts), message.attempts.toString())
                }
            }
            if (!last) Hairline(start = 74.dp)
        }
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

// ───────────────────────────── helpers ─────────────────────────────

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
