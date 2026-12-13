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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.nogorpay.app.R
import com.nogorpay.app.core.Audit
import com.nogorpay.app.core.AuditEntry
import com.nogorpay.app.core.Check
import com.nogorpay.app.core.CheckId
import com.nogorpay.app.core.Integrity
import com.nogorpay.app.core.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SecurityScreen(store: SecureStore, onBack: () -> Unit) {
    val c = LocalPalette.current
    val context = LocalContext.current
    var checks by remember { mutableStateOf(emptyList<Check>()) }
    var log by remember { mutableStateOf(emptyList<AuditEntry>()) }

    LaunchedEffect(Unit) {
        val (found, entries) = withContext(Dispatchers.IO) {
            Integrity.scan(context, store.hardwareBacked()) to Audit.get(context).recent(60)
        }
        checks = found
        log = entries
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack) { Text("\u2039  " + stringResource(R.string.back), color = c.ok) }
        Text(stringResource(R.string.sec_check_log), style = MaterialTheme.typography.headlineMedium)

        SectionLabel(stringResource(R.string.sec_check))
        Panel {
            checks.forEachIndexed { index, check ->
                if (index > 0) Hairline()
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(checkTitle(check.id), modifier = Modifier.weight(1f))
                        Text(
                            stringResource(if (check.ok) R.string.check_pass else R.string.check_review),
                            color = if (check.ok) c.ok else c.bad,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (!check.ok) {
                        Text(checkHint(check.id), color = c.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Text(
            stringResource(R.string.check_note),
            color = c.muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )

        SectionLabel(stringResource(R.string.sec_log))
        Panel {
            if (log.isEmpty()) {
                Text(stringResource(R.string.log_empty), color = c.muted, modifier = Modifier.padding(vertical = 12.dp))
            }
            log.forEachIndexed { index, entry ->
                if (index > 0) Hairline()
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row {
                        Text(entry.kind, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(formatDateTime(entry.time), color = c.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (entry.detail.isNotBlank()) {
                        Text(entry.detail, color = c.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun checkTitle(id: CheckId): String = stringResource(
    when (id) {
        CheckId.SCREEN_LOCK -> R.string.chk_screenlock
        CheckId.HARDWARE_KEY -> R.string.chk_hwkey
        CheckId.ROOT -> R.string.chk_root
        CheckId.DEBUG_BUILD -> R.string.chk_debug
        CheckId.EMULATOR -> R.string.chk_emulator
        CheckId.AUTO_TIME -> R.string.req_time
    }
)

@Composable
private fun checkHint(id: CheckId): String = stringResource(
    when (id) {
        CheckId.SCREEN_LOCK -> R.string.hint_screenlock
        CheckId.HARDWARE_KEY -> R.string.hint_hwkey
        CheckId.ROOT -> R.string.hint_root
        CheckId.DEBUG_BUILD -> R.string.hint_debug
        CheckId.EMULATOR -> R.string.hint_emulator
        CheckId.AUTO_TIME -> R.string.req_time_why
    }
)
