package com.nogorpay.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.nogorpay.app.R
import com.nogorpay.app.core.Delivery
import com.nogorpay.app.core.Inbox
import com.nogorpay.app.core.InboxItem
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Protocol
import com.nogorpay.app.core.Readiness
import com.nogorpay.app.core.Snapshot
import com.nogorpay.app.core.formatAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wallet messages that are already on this phone, read straight from the SMS inbox.
 * If this list shows a payment, the app can see the phone's messages. Message text is never shown or stored here.
 */
@Composable
fun InboxTab(
    readiness: Readiness,
    snap: Snapshot,
    masked: Boolean,
    onAllow: () -> Unit,
    onChecked: () -> Unit,
) {
    val c = LocalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val outbox = remember { Outbox.get(context) }
    val version by outbox.version.collectAsState()

    var items by remember { mutableStateOf<List<InboxItem>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(version, reload, readiness.inbox) {
        items = withContext(Dispatchers.IO) { Inbox.scan(context, 100) }
    }

    val list = items
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)) {
        item {
            Text(stringResource(R.string.tab_inbox), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.inbox_sub), color = c.muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))

            if (!readiness.inbox) {
                Panel {
                    InfoRow(
                        stringResource(R.string.req_inbox),
                        stringResource(R.string.inbox_need_permission),
                        Tone.Bad,
                        stringResource(R.string.action_allow),
                        onAllow,
                    )
                }
            } else {
                Panel {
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
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = stringResource(if (busy) R.string.inbox_checking else R.string.inbox_check),
                    enabled = !busy,
                ) {
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { Inbox.sync(context) }
                        note = if (result.error != null) {
                            context.getString(R.string.err_unknown, result.error)
                        } else {
                            context.getString(R.string.inbox_checked, result.queued)
                        }
                        reload++
                        onChecked()
                        busy = false
                    }
                }
                note?.let {
                    Text(it, color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                if (list != null && list.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Panel {
                        Row(Modifier.padding(vertical = 16.dp)) {
                            Stat(list.size.toString(), stringResource(R.string.inbox_found))
                            Stat(list.count { it.incoming && it.state != null }.toString(), stringResource(R.string.inbox_sent))
                            Stat(list.count { !it.incoming }.toString(), stringResource(R.string.inbox_skipped))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (list == null) {
                    Text(
                        stringResource(R.string.inbox_loading),
                        color = c.muted,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else if (list.isEmpty()) {
                    Text(
                        stringResource(R.string.inbox_empty),
                        color = c.muted,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
        }
        if (readiness.inbox && list != null) {
            itemsIndexed(list) { index, item ->
                InboxRow(item, masked, expanded = open == index) {
                    open = if (open == index) null else index
                }
            }
        }
    }
}

@Composable
private fun InboxRow(item: InboxItem, masked: Boolean, expanded: Boolean, onToggle: () -> Unit) {
    val c = LocalPalette.current
    val state = item.state
    val (label, tone) = when {
        !item.incoming -> stringResource(R.string.inbox_ignored) to Tone.Muted
        state == null -> stringResource(R.string.inbox_not_sent) to Tone.Muted
        else -> when (state) {
            Delivery.PENDING -> stringResource(R.string.state_pending) to Tone.Muted
            Delivery.VERIFIED -> stringResource(R.string.state_verified) to Tone.Ok
            Delivery.AWAITING -> stringResource(R.string.state_awaiting) to Tone.Muted
            Delivery.NO_MATCH -> stringResource(R.string.state_no_match) to Tone.Warn
            Delivery.DUPLICATE -> stringResource(R.string.state_duplicate) to Tone.Muted
            Delivery.REJECTED -> stringResource(R.string.state_rejected) to Tone.Bad
        }
    }
    Column(Modifier.fillMaxWidth().softClick(pressedScale = 1f, onClick = onToggle)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ProviderMark(item.gateway)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(formatAmount(item.amount, masked), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Protocol.gatewayName(item.gateway)} \u00B7 ${formatDateTime(item.time)}",
                    color = c.muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(6.dp))
                StatusChip(label, tone)
            }
        }
        if (expanded) {
            Column(Modifier.padding(start = 54.dp, bottom = 12.dp)) {
                item.trxId?.let { InboxDetail(stringResource(R.string.detail_trx), it) }
                item.party?.let { InboxDetail(stringResource(R.string.detail_from), it) }
            }
        }
        Hairline(Modifier.padding(start = 54.dp))
    }
}

@Composable
private fun InboxDetail(label: String, value: String) {
    val c = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = c.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}
