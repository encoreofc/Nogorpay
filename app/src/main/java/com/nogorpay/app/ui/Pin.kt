package com.nogorpay.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.nogorpay.app.R
import com.nogorpay.app.core.AppLock
import com.nogorpay.app.core.Audit
import com.nogorpay.app.core.PinResult
import com.nogorpay.app.core.PinStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun waitText(ms: Long): String {
    val seconds = (ms + 999L) / 1000L
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}

/**
 * Asks for the app PIN. Used to open the app and to confirm a change in Settings.
 * Wrong tries are counted by [PinStore] on disk, so leaving the screen or the app does not reset them.
 * "Forgot PIN" proves it is the phone's owner with the phone's own lock, then lets a new PIN be made.
 */
@Composable
fun PinEntryScreen(title: String, biometric: Boolean, onCancel: (() -> Unit)?, onSuccess: () -> Unit) {
    val c = LocalPalette.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    ForceSecureWindow()
    val activity = remember(context) { context.findActivity() as? FragmentActivity }
    val pins = remember { PinStore(context) }
    val length = remember { pins.length() }
    val bioReady = remember(biometric) { biometric && AppLock.biometricAvailable(context) }
    val canReset = remember { AppLock.available(context) }

    var resetting by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(0) }
    var wait by remember { mutableLongStateOf(pins.remaining()) }
    var unreadable by remember { mutableStateOf(!pins.has()) }
    val shake = remember { Animatable(0f) }

    val bioTitle = stringResource(R.string.lock_prompt_title)
    val usePin = stringResource(R.string.pin_use)
    val ownerTitle = stringResource(R.string.lock_prompt_title)
    val ownerSubtitle = stringResource(R.string.lock_prompt_confirm)

    val promptBio: () -> Unit = {
        activity?.let {
            AppLock.promptBiometric(it, bioTitle, usePin) {
                haptics.confirm()
                onSuccess()
            }
        }
    }
    LaunchedEffect(Unit) { if (bioReady && wait == 0L && !unreadable) promptBio() }
    LaunchedEffect(wait > 0L) {
        while (pins.remaining() > 0L) {
            wait = pins.remaining()
            delay(250)
        }
        wait = 0L
    }

    val submit: (String) -> Unit = { pin ->
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) { pins.verify(pin) }
            when (result) {
                is PinResult.Ok -> {
                    haptics.confirm()
                    onSuccess()
                }
                is PinResult.Wrong -> {
                    haptics.reject()
                    left = result.left
                    wrong = true
                    flash = true
                    shake.snapTo(0f)
                    shake.animateTo(0f, keyframes<Float> {
                        durationMillis = 360
                        -14f at 60
                        14f at 120
                        -10f at 180
                        10f at 240
                        -4f at 300
                    })
                    entered = ""
                    flash = false
                }
                is PinResult.Wait -> {
                    haptics.reject()
                    wrong = false
                    wait = result.ms
                    entered = ""
                }
                is PinResult.Unreadable -> {
                    haptics.reject()
                    unreadable = true
                    entered = ""
                }
            }
            busy = false
        }
    }
    val onDigit: (Char) -> Unit = { digit ->
        if (!busy && wait == 0L && !unreadable && entered.length < length) {
            wrong = false
            entered += digit
            if (entered.length == length) submit(entered)
        }
    }
    val onBackspace: () -> Unit = {
        if (!busy && entered.isNotEmpty()) entered = entered.dropLast(1)
    }

    if (resetting) {
        PinSetupScreen(onCancel = { resetting = false }, onDone = { onSuccess() })
        return
    }

    val message: String? = when {
        unreadable -> stringResource(R.string.pin_unreadable)
        wait > 0L -> stringResource(R.string.pin_wait, waitText(wait))
        wrong && left in 1..2 -> stringResource(R.string.pin_wrong_left, left)
        wrong -> stringResource(R.string.pin_wrong)
        else -> null
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 640.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (onCancel != null) {
                Box(Modifier.fillMaxWidth()) { BackBar("", onCancel) }
            } else {
                Spacer(Modifier.height(24.dp))
            }
            Spacer(Modifier.weight(1f))
            LockMark(open = false, boxSize = if (compact) 56.dp else 72.dp)
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(20.dp))
            PinDots(length, entered.length, flash, shake)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (message != null) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (wrong) c.bad else c.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            PinPad(
                keySize = if (compact) 60.dp else 72.dp,
                enabled = !busy && wait == 0L && !unreadable,
                onDigit = onDigit,
                onBackspace = onBackspace,
                bio = if (bioReady && wait == 0L && !unreadable) promptBio else null,
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.height(52.dp), contentAlignment = Alignment.Center) {
                if (canReset) {
                    TextAction(stringResource(R.string.pin_forgot), color = c.muted) {
                        activity?.let { AppLock.prompt(it, ownerTitle, ownerSubtitle) { resetting = true } }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Make a PIN: choose 4 or 6 digits, type it, type it again. Nothing is saved until both match. */
@Composable
fun PinSetupScreen(onCancel: () -> Unit, onDone: () -> Unit) {
    val c = LocalPalette.current
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    ForceSecureWindow()
    val pins = remember { PinStore(context) }
    val audit = remember { Audit.get(context) }

    var length by rememberSaveable { mutableIntStateOf(6) }
    var first by remember { mutableStateOf<String?>(null) }
    var entered by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    var problem by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }

    val fail: suspend (Int) -> Unit = { res ->
        haptics.reject()
        problem = res
        flash = true
        shake.snapTo(0f)
        shake.animateTo(0f, keyframes<Float> {
            durationMillis = 360
            -14f at 60
            14f at 120
            -10f at 180
            10f at 240
            -4f at 300
        })
        entered = ""
        flash = false
    }
    val onDigit: (Char) -> Unit = { digit ->
        if (!busy && entered.length < length) {
            problem = 0
            entered += digit
            if (entered.length == length) {
                val pin = entered
                val firstPin = first
                scope.launch {
                    busy = true
                    when {
                        firstPin == null && PinStore.isWeak(pin) -> fail(R.string.pin_weak)
                        firstPin == null -> {
                            delay(140)
                            first = pin
                            entered = ""
                        }
                        firstPin == pin -> {
                            withContext(Dispatchers.IO) { pins.set(pin) }
                            audit.log("pin_set", "")
                            haptics.confirm()
                            onDone()
                        }
                        else -> {
                            first = null
                            fail(R.string.pin_mismatch)
                        }
                    }
                    busy = false
                }
            }
        }
    }
    val onBackspace: () -> Unit = {
        if (!busy && entered.isNotEmpty()) entered = entered.dropLast(1)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 640.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth()) { BackBar("", onCancel) }
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(if (first == null) R.string.pin_create else R.string.pin_confirm),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(16.dp))
            Box(Modifier.height(48.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (first == null && entered.isEmpty()) {
                    Segmented(
                        options = listOf(stringResource(R.string.pin_len_4), stringResource(R.string.pin_len_6)),
                        selected = if (length == 4) 0 else 1,
                        modifier = Modifier.fillMaxWidth(0.7f),
                    ) { length = if (it == 0) 4 else 6 }
                }
            }
            Spacer(Modifier.height(16.dp))
            PinDots(length, entered.length, flash, shake)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (problem != 0) {
                    Text(stringResource(problem), style = MaterialTheme.typography.bodyMedium, color = c.bad, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.weight(1f))
            PinPad(
                keySize = if (compact) 60.dp else 72.dp,
                enabled = !busy,
                onDigit = onDigit,
                onBackspace = onBackspace,
                bio = null,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PinDots(length: Int, filled: Int, error: Boolean, shake: Animatable<Float, AnimationVector1D>) {
    val c = LocalPalette.current
    val density = LocalDensity.current.density
    Row(
        Modifier.graphicsLayer { translationX = shake.value * density },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(length) { index ->
            val on = index < filled
            val fill by animateColorAsState(
                when {
                    error -> c.bad
                    on -> c.accent
                    else -> Color.Transparent
                },
                tween(120),
                label = "pin-dot",
            )
            val scale by animateFloatAsState(if (on) 1f else 0.85f, tween(120), label = "pin-dot-scale")
            Box(
                Modifier
                    .size(16.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(CircleShape)
                    .background(fill)
                    .border(1.5.dp, if (error) c.bad else if (on) c.accent else c.muted.copy(alpha = 0.5f), CircleShape),
            )
        }
    }
}

/** Three rows of digits, then a fingerprint key (when [bio] is given), 0 and backspace. Every key gives a tick. */
@Composable
fun PinPad(
    keySize: Dp,
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    bio: (() -> Unit)?,
) {
    val c = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                row.forEach { digit ->
                    PinKey(keySize, enabled, filled = true, onClick = { onDigit(digit) }) {
                        Text(digit.toString(), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp), color = c.text)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Box(Modifier.size(keySize), contentAlignment = Alignment.Center) {
                if (bio != null) {
                    Box(
                        Modifier.size(keySize).softClick(role = Role.Button, pressedScale = 0.9f, shape = CircleShape, onClick = bio),
                        contentAlignment = Alignment.Center,
                    ) { Ico(I.Fingerprint, c.accent, 30.dp) }
                }
            }
            PinKey(keySize, enabled, filled = true, onClick = { onDigit('0') }) {
                Text("0", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp), color = c.text)
            }
            PinKey(keySize, enabled, filled = false, onClick = onBackspace) { Ico(I.Backspace, c.muted, 28.dp) }
        }
    }
}

@Composable
private fun PinKey(keySize: Dp, enabled: Boolean, filled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = LocalPalette.current
    Box(
        Modifier
            .size(keySize)
            .softClick(enabled = enabled, role = Role.Button, pressedScale = 0.9f, shape = CircleShape, onClick = onClick)
            .then(if (filled) Modifier.background(c.surface) else Modifier),
        contentAlignment = Alignment.Center,
    ) { content() }
}
