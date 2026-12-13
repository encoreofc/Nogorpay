package com.nogorpay.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.nogorpay.app.core.AppLock
import com.nogorpay.app.core.Audit
import com.nogorpay.app.core.DeliveryWorker
import com.nogorpay.app.core.Outbox
import com.nogorpay.app.core.Diag
import com.nogorpay.app.core.Prefs
import com.nogorpay.app.core.SecureStore
import com.nogorpay.app.core.WatchService

@Composable
fun App() {
    val c = LocalPalette.current
    val context = LocalContext.current
    val store = remember { SecureStore(context) }
    val prefs = remember { Prefs.get(context) }
    val audit = remember { Audit.get(context) }
    val ps by prefs.state.collectAsState()
    val locked by AppLock.locked.collectAsState()
    var pairing by remember { mutableStateOf(store.load()) }

    // Wipes the pairing, the queue and the schedule. The security log stays: it never holds SMS text or secrets.
    val reset: () -> Unit = {
        pairing?.let { audit.log("unpair", it.host) }
        store.clear()
        Outbox.get(context).clearAll()
        DeliveryWorker.cancelAll(context)
        WatchService.stop(context)
        Diag.clear(context)
        prefs.update { it.copy(setupSeen = false) }
        pairing = null
    }

    Surface(color = c.bg, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val current = pairing
            when {
                ps.lockEnabled && locked -> LockScreen()
                current == null -> PairScreen { paired ->
                    store.save(paired)
                    audit.log("pair", paired.host)
                    DeliveryWorker.schedule(context)
                    WatchService.ensureRunning(context)
                    pairing = paired
                }
                !ps.setupSeen -> SetupScreen()
                else -> MainScreen(
                    pairing = current,
                    store = store,
                    onReset = reset,
                    onRepaired = { repaired ->
                        // Same phone, new address: the queue and the history stay.
                        store.save(repaired)
                        audit.log("repair", repaired.host)
                        DeliveryWorker.schedule(context)
                        WatchService.ensureRunning(context)
                        pairing = repaired
                    },
                )
            }
        }
    }
}
