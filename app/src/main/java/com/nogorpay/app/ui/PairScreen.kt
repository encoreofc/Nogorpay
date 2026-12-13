package com.nogorpay.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nogorpay.app.R
import com.nogorpay.app.core.PairClient
import com.nogorpay.app.core.PairCode
import com.nogorpay.app.core.PairResult
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.PairingCode
import com.nogorpay.app.core.Server
import com.nogorpay.app.core.ServerAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connects this phone to a server. Two ways:
 *  - Server + code: type the server address and the short one-time code from the console. The phone asks that
 *    server for its credentials over HTTPS, so the secret is made by the server and never typed or pasted.
 *  - Full code: paste the long NP1 code (the older way, still supported).
 * With [changing] the same screen moves an already connected phone to another address; history is kept.
 */
@Composable
fun PairScreen(changing: Boolean = false, onBack: (() -> Unit)? = null, onPaired: (Pairing) -> Unit) {
    val c = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHaptics.current
    ForceSecureWindow()
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableIntStateOf(0) }
    var server by rememberSaveable { mutableStateOf("") }
    // Not saved across process death: a code is a credential.
    var code by remember { mutableStateOf("") }
    var full by remember { mutableStateOf("") }
    var failure by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val base = remember(server) { ServerAddress.normalize(server) }
    val shortCode = remember(code) { PairCode.normalize(code) }
    val parsed = remember(full) { PairingCode.parse(full) }

    Column(Modifier.fillMaxSize()) {
        if (onBack != null) BackBar(stringResource(R.string.pair_change_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (!changing) {
                Spacer(Modifier.height(40.dp))
                ShieldMark(64.dp)
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, color = c.muted)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.pair_title), style = MaterialTheme.typography.headlineMedium)
            } else {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.pair_change_note), style = MaterialTheme.typography.bodyLarge, color = c.muted)
            }
            Spacer(Modifier.height(24.dp))
            Segmented(
                options = listOf(stringResource(R.string.pair_tab_code), stringResource(R.string.pair_tab_full)),
                selected = mode,
            ) {
                mode = it
                failure = null
            }
            Spacer(Modifier.height(20.dp))

            if (mode == 0) {
                Field(
                    value = server,
                    onValueChange = { server = it; failure = null },
                    label = stringResource(R.string.pair_server),
                    placeholder = "your-server.workers.dev",
                    icon = I.Server,
                    error = server.isNotBlank() && base == null,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    trailing = {
                        TextAction(stringResource(R.string.pair_paste)) {
                            clipboard.getText()?.text?.let { server = it.trim(); failure = null }
                        }
                    },
                )
                HelperLine(server.isNotBlank()) {
                    if (base != null) {
                        Text(base, style = MaterialTheme.typography.bodySmall, color = c.muted, fontFamily = FontFamily.Monospace)
                    } else {
                        Text(stringResource(R.string.pair_server_invalid), style = MaterialTheme.typography.bodySmall, color = c.bad)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Field(
                    value = code,
                    onValueChange = { code = it.take(40); failure = null },
                    label = stringResource(R.string.pair_code_label),
                    placeholder = "ABCD-EFGH",
                    icon = I.Key,
                    mono = true,
                    keyboard = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done,
                    ),
                    trailing = {
                        TextAction(stringResource(R.string.pair_paste)) {
                            clipboard.getText()?.text?.let { code = it.trim().take(40); failure = null }
                        }
                    },
                )
            } else {
                Field(
                    value = full,
                    onValueChange = { full = it; failure = null },
                    label = stringResource(R.string.pair_full_label),
                    placeholder = "NP1.\u2026",
                    icon = I.Key,
                    mono = true,
                    error = full.isNotBlank() && parsed == null,
                    transform = PasswordVisualTransformation(),
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailing = {
                        TextAction(stringResource(R.string.pair_paste)) {
                            clipboard.getText()?.text?.let {
                                full = it
                                failure = null
                                // The code holds this phone's secret: do not leave it on the clipboard.
                                clipboard.setText(AnnotatedString(""))
                            }
                        }
                    },
                )
                if (full.isNotBlank() && parsed == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.pair_invalid), color = c.bad, style = MaterialTheme.typography.bodySmall)
                }
                parsed?.let {
                    Spacer(Modifier.height(12.dp))
                    Panel { FactRow(I.Server, stringResource(R.string.pair_server), it.host, mono = true) }
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.pair_secret_warning), color = c.muted, style = MaterialTheme.typography.bodySmall)
            }

            failure?.let {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ico(I.Alert, c.bad, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(errorText(it), color = c.bad, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Spacer(Modifier.height(24.dp))
            val ready = if (mode == 0) base != null && shortCode != null else parsed != null
            PrimaryButton(
                text = stringResource(if (busy) R.string.pair_connecting else R.string.pair_connect),
                enabled = ready && !busy,
            ) {
                busy = true
                failure = null
                scope.launch {
                    if (mode == 0) {
                        val target = base
                        val oneTime = shortCode
                        if (target == null || oneTime == null) {
                            busy = false
                            return@launch
                        }
                        val result = withContext(Dispatchers.IO) { PairClient.request(target, oneTime) }
                        busy = false
                        when (result) {
                            is PairResult.Done -> {
                                haptics.confirm()
                                onPaired(result.pairing)
                            }
                            is PairResult.Failed -> {
                                haptics.reject()
                                failure = result.code
                            }
                        }
                    } else {
                        val target = parsed
                        if (target == null) {
                            busy = false
                            return@launch
                        }
                        val result = withContext(Dispatchers.IO) { Server.ping(target) }
                        busy = false
                        if (result == null) {
                            haptics.confirm()
                            onPaired(target)
                        } else {
                            haptics.reject()
                            failure = result
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Small helper line under a field. Takes no space while the field is empty. */
@Composable
private fun HelperLine(visible: Boolean, content: @Composable () -> Unit) {
    if (visible) {
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp)) { content() }
    }
}
