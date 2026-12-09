package com.nogorpay.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nogorpay.app.core.ApiClient
import com.nogorpay.app.core.Delivery
import com.nogorpay.app.core.DeliveryWorker
import com.nogorpay.app.core.Message
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Pairing
import com.nogorpay.app.core.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun App() {
    val context = LocalContext.current
    val store = remember { SecureStore(context) }
    var pairing by remember { mutableStateOf(store.load()) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        val modifier = Modifier.fillMaxSize().padding(insets).padding(horizontal = 20.dp)
        val current = pairing
        if (current == null) {
            PairScreen(modifier) { store.save(it); pairing = it }
        } else {
            HomeScreen(modifier, current) {
                store.clear()
                Outbox.get(context).clear()
                pairing = null
            }
        }
    }
}

private fun check(pairing: Pairing): String? = try {
    val response = ApiClient.post(pairing, "/api/v1/device/ping", JSONObject())
    if (response.code == 200) null else response.body.optString("error", "HTTP ${response.code}")
} catch (e: Exception) {
    "Cannot reach the server"
}

private fun explain(error: String) = when (error) {
    "CLOCK_SKEW" -> "Turn on automatic date and time"
    "DEVICE_REVOKED" -> "This device was revoked"
    "UNAUTHORIZED" -> "Pairing code is not valid"
    "TOO_MANY_ATTEMPTS" -> "Too many attempts. Wait 15 minutes"
    else -> error
}

@Composable
private fun PairScreen(modifier: Modifier, onPaired: (Pairing) -> Unit) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(32.dp))
        Text("NogorPay", style = MaterialTheme.typography.titleLarge)
        Text("Paste the pairing code from your console to connect this phone.", color = Muted)
        OutlinedTextField(
            value = code,
            onValueChange = { code = it; error = null },
            label = { Text("Pairing code") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = Bad, style = MaterialTheme.typography.bodySmall) }
        Button(
            enabled = !busy && code.isNotBlank(),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val parsed = SecureStore.parseCode(code)
                if (parsed == null) {
                    error = "Pairing code is not valid"
                } else {
                    busy = true
                    scope.launch {
                        val failure = withContext(Dispatchers.IO) { check(parsed) }
                        busy = false
                        if (failure == null) onPaired(parsed) else error = explain(failure)
                    }
                }
            },
        ) { Text(if (busy) "Connecting" else "Connect") }
        // The server address is shown by the code itself; verify it before connecting.
        SecureStore.parseCode(code)?.let {
            Text("Server: ${it.baseUrl}", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun hasSmsPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

private fun unrestricted(context: Context) =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

@Composable
private fun HomeScreen(modifier: Modifier, pairing: Pairing, onDisconnect: () -> Unit) {
    val context = LocalContext.current
    val outbox = remember { Outbox.get(context) }
    val version by outbox.version.collectAsState()
    var messages by remember { mutableStateOf(emptyList<Message>()) }
    var sms by remember { mutableStateOf(hasSmsPermission(context)) }
    var battery by remember { mutableStateOf(unrestricted(context)) }
    var server by remember { mutableStateOf<String?>("Checking") }
    var confirm by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sms = it }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        sms = hasSmsPermission(context)
        battery = unrestricted(context)
        refresh++
        DeliveryWorker.schedule(context)
        DeliveryWorker.sendNow(context)
    }
    LaunchedEffect(version) { messages = withContext(Dispatchers.IO) { outbox.recent() } }
    LaunchedEffect(refresh) {
        server = withContext(Dispatchers.IO) { check(pairing) }?.let(::explain)
    }

    LazyColumn(modifier) {
        item {
            Spacer(Modifier.height(24.dp))
            Text("NogorPay", style = MaterialTheme.typography.titleLarge)
            Text(Uri.parse(pairing.baseUrl).host.orEmpty(), color = Muted, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))

            Panel {
                StatusRow("Server", server ?: "Connected", server == null, "Retry") { server = "Checking"; refresh++ }
                HorizontalDivider(color = Border)
                StatusRow("SMS access", if (sms) "Allowed" else "Required", sms, "Allow") {
                    permission.launch(Manifest.permission.RECEIVE_SMS)
                }
                HorizontalDivider(color = Border)
                StatusRow("Background use", if (battery) "Unrestricted" else "May be delayed", battery, "Settings") {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
            if (!sms) {
                Text(
                    "If Android blocks the permission: App info, menu, Allow restricted settings.",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    )
                }) { Text("Open app info", color = Ok) }
            }

            Spacer(Modifier.height(24.dp))
            Text("Activity", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (messages.isEmpty()) Text("Received payments will appear here.", color = Muted)
        }
        items(messages, key = { it.id }) { MessageRow(it) }
        item {
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = { confirm = true }, shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Disconnect", color = Bad)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Disconnect this phone?") },
            text = { Text("Payments will stop being verified. Unsent messages are deleted.") },
            confirmButton = { TextButton(onClick = onDisconnect) { Text("Disconnect", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel", color = Muted) } },
        )
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(horizontal = 16.dp)) { content() } }
}

@Composable
private fun StatusRow(label: String, value: String, good: Boolean, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Muted, style = MaterialTheme.typography.bodySmall)
            Text(value, color = if (good) Ok else MaterialTheme.colorScheme.onSurface)
        }
        if (!good) TextButton(onClick = onAction) { Text(action, color = Ok) }
    }
}

@Composable
private fun MessageRow(message: Message) {
    val (label, color) = when (message.state) {
        Delivery.PENDING -> "Waiting to send" to Muted
        Delivery.VERIFIED -> "Verified" to Ok
        Delivery.NO_MATCH -> "No matching order" to Muted
        Delivery.DUPLICATE -> "Already recorded" to Muted
        Delivery.REJECTED -> "Not accepted" to Bad
    }
    val amount = Regex("Tk ?([0-9][0-9,]*\\.[0-9]{2})").find(message.body)?.groupValues?.get(1) ?: "—"
    val name = mapOf("bkash" to "bKash", "nagad" to "Nagad", "rocket" to "Rocket")[message.gateway] ?: message.gateway
    val time = remember(message.smsTime) { SimpleDateFormat("d MMM, h:mm a", Locale.US).format(Date(message.smsTime)) }

    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("৳$amount", fontFamily = FontFamily.Monospace)
                Text("$name · $time", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Text(label, color = color, style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider(color = Border)
    }
}
