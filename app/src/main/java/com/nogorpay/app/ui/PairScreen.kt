package com.nogorpay.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nogorpay.app.R
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.PairingCode
import com.nogorpay.app.core.Server
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PairScreen(onPaired: (Pairing) -> Unit) {
    val c = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHaptics.current
    ForceSecureWindow()
    val scope = rememberCoroutineScope()
    // Not saved across process death: the code contains the device secret.
    var code by remember { mutableStateOf("") }
    var failure by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val parsed = remember(code) { PairingCode.parse(code) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(40.dp))
        ShieldMark(72.dp)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, color = c.muted)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.pair_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.pair_body), color = c.muted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))

        Panel {
            Column(Modifier.padding(vertical = 4.dp)) {
                TrustLine(stringResource(R.string.pair_trust1_t), stringResource(R.string.pair_trust1_b))
                Hairline()
                TrustLine(stringResource(R.string.pair_trust2_t), stringResource(R.string.pair_trust2_b))
                Hairline()
                TrustLine(stringResource(R.string.pair_trust3_t), stringResource(R.string.pair_trust3_b))
            }
        }
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = code,
            onValueChange = { code = it; failure = null },
            label = { Text(stringResource(R.string.pair_code_label)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.accent, unfocusedBorderColor = c.border,
                focusedLabelColor = c.ok, unfocusedLabelColor = c.muted,
                focusedContainerColor = c.surface, unfocusedContainerColor = c.surface,
                cursorColor = c.accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row {
            TextButton(onClick = { clipboard.getText()?.text?.let {
                    code = it
                    failure = null
                    // The code holds this phone's secret: do not leave it on the clipboard.
                    clipboard.setText(AnnotatedString(""))
                } }) {
                Text(stringResource(R.string.pair_paste), color = c.ok, style = MaterialTheme.typography.labelLarge)
            }
        }

        if (code.isNotBlank() && parsed == null) {
            Text(stringResource(R.string.pair_invalid), color = c.bad, style = MaterialTheme.typography.bodySmall)
        }
        failure?.let { Text(errorText(it), color = c.bad, style = MaterialTheme.typography.bodySmall) }

        parsed?.let {
            Spacer(Modifier.height(8.dp))
            Panel { InfoRow(stringResource(R.string.pair_server), it.host) }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.pair_verify_host), color = c.muted, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = stringResource(if (busy) R.string.pair_connecting else R.string.pair_connect),
            enabled = parsed != null && !busy,
        ) {
            val target = parsed ?: return@PrimaryButton
            busy = true
            failure = null
            scope.launch {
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
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.pair_secret_warning),
            color = c.muted,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}
