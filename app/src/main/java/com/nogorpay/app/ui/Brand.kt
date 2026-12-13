package com.nogorpay.app.ui

import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.nogorpay.app.core.Prefs
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nogorpay.app.core.Protocol
import kotlin.math.cos
import kotlin.math.sin

object Brand {
    /** Wallet colours, used only to tell wallets apart (share bar, logo fallback). */
    fun color(gateway: String): Color = when (gateway) {
        "bkash" -> Color(0xFFE2136E)
        "nagad" -> Color(0xFFF26B21)
        "rocket" -> Color(0xFF8C3494)
        else -> Color(0xFF8DB5A6)
    }
}

/**
 * The wallet's own logo, on a white tile so it reads in light and dark. Put the files in
 * res/drawable as logo_bkash, logo_nagad, logo_rocket (png, webp or xml) and they are used with no code change.
 * Until a file exists, a brand-coloured tile with the initial is shown.
 */
@Composable
fun ProviderMark(gateway: String, size: Dp = 40.dp) {
    val context = LocalContext.current
    val res = remember(gateway) { context.resources.getIdentifier("logo_$gateway", "drawable", context.packageName) }
    val shape = RoundedCornerShape(size / 4)
    if (res != 0) {
        Box(
            Modifier.size(size).clip(shape).background(Color.White).padding(size / 8),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(res),
                contentDescription = Protocol.gatewayName(gateway),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
    } else {
        Box(Modifier.size(size).clip(shape).background(Brand.color(gateway)), contentAlignment = Alignment.Center) {
            Text(Protocol.gatewayName(gateway).take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

/** Solid, filled tab icons. Colour comes from the caller so selection can fade between tones. */
@Composable
fun NavIcon(index: Int, tint: Color) {
    Canvas(Modifier.size(24.dp)) {
        val s = size.width / 24f
        fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) =
            RoundRect(x * s, y * s, (x + w) * s, (y + h) * s, CornerRadius(r * s))
        when (index) {
            0 -> listOf(3f to 3f, 14f to 3f, 3f to 14f, 14f to 14f).forEach { (x, y) ->
                drawRoundRect(tint, Offset(x * s, y * s), Size(7f * s, 7f * s), CornerRadius(2.2f * s))
            }
            1 -> drawPath(
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRoundRect(rr(4.5f, 2.5f, 15f, 19f, 3f))
                    addRoundRect(rr(8f, 7f, 8f, 1.8f, 0.9f))
                    addRoundRect(rr(8f, 11f, 8f, 1.8f, 0.9f))
                    addRoundRect(rr(8f, 15f, 5f, 1.8f, 0.9f))
                },
                tint,
            )
            2 -> drawPath(
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    moveTo(3f * s, 13f * s); lineTo(6f * s, 4.5f * s); lineTo(18f * s, 4.5f * s); lineTo(21f * s, 13f * s)
                    lineTo(21f * s, 19f * s); lineTo(3f * s, 19f * s); close()
                    moveTo(8f * s, 13f * s); lineTo(9.6f * s, 16f * s); lineTo(14.4f * s, 16f * s); lineTo(16f * s, 13f * s); close()
                },
                tint,
            )
            else -> {
                drawRoundRect(tint, Offset(3f * s, 5.5f * s), Size(8f * s, 3f * s), CornerRadius(1.5f * s))
                drawRoundRect(tint, Offset(19f * s, 5.5f * s), Size(2f * s, 3f * s), CornerRadius(1f * s))
                drawCircle(tint, radius = 3.4f * s, center = Offset(15f * s, 7f * s))
                drawRoundRect(tint, Offset(3f * s, 15.5f * s), Size(2f * s, 3f * s), CornerRadius(1f * s))
                drawRoundRect(tint, Offset(13f * s, 15.5f * s), Size(8f * s, 3f * s), CornerRadius(1.5f * s))
                drawCircle(tint, radius = 3.4f * s, center = Offset(9f * s, 17f * s))
            }
        }
    }
}

/**
 * The ring closes to the answer's colour, then the mark is written in stroke by stroke: a tick when all is well,
 * a bar and dot when something needs a fix. Same technique and timings as the root hero it is modelled on.
 */
@Composable
fun HeroMark(ok: Boolean, size: Dp = 64.dp) {
    val c = LocalPalette.current
    val tone by animateColorAsState(if (ok) c.accent else c.bad, tween(450), label = "hero-mark-tone")
    val track = (if (ok) c.onAccentContainer else c.onBadContainer).copy(alpha = 0.16f)
    val tick = remember { PathParser().parsePathString("M68 104 L92 128 L134 76").toPath() }
    val bar = remember { PathParser().parsePathString("M100 70 L100 110").toPath() }
    val dot = remember { PathParser().parsePathString("M100 132 L100 132.5").toPath() }
    val ring = remember { Animatable(0f) }
    val mark = remember { Animatable(0f) }
    LaunchedEffect(ok) {
        mark.snapTo(0f)
        ring.snapTo(0f)
        ring.animateTo(if (ok) 1f else 0.72f, tween(750, easing = FastOutSlowInEasing))
        mark.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
    }
    Canvas(Modifier.size(size)) {
        val s = this.size.height / 200f
        val left = (this.size.width - 200f * s) / 2f
        withTransform({
            translate(left = left, top = 0f)
            scale(scaleX = s, scaleY = s, pivot = Offset.Zero)
        }) {
            val topLeft = Offset(10f, 10f)
            val box = Size(180f, 180f)
            drawArc(track, 0f, 360f, false, topLeft, box, style = Stroke(width = 14f))
            drawArc(tone, -90f, 360f * ring.value, false, topLeft, box, style = Stroke(width = 14f, cap = StrokeCap.Round))
            if (ok) {
                drawTrimmed(tick, tone, mark.value, 18f)
            } else {
                drawTrimmed(bar, tone, mark.value, 18f)
                if (mark.value > 0.95f) drawTrimmed(dot, tone, 1f, 20f)
            }
        }
    }
}

/** Draws the first [fraction] of a single-stroke path, so a mark can write itself in. */
private fun DrawScope.drawTrimmed(path: Path, color: Color, fraction: Float, width: Float) {
    if (fraction <= 0f) return
    val measure = PathMeasure()
    measure.setPath(path, false)
    val part = Path()
    measure.getSegment(0f, measure.length * fraction.coerceIn(0f, 1f), part, true)
    drawPath(part, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Keeps this screen out of screenshots and the recents preview, whatever the "allow screenshots" setting says. */
@Composable
fun ForceSecureWindow() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (Prefs.get(context).state.value.allowScreenshots) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

class DayBar(val label: String, val full: String, val parts: List<Pair<String, Double>>, val today: Boolean) {
    val total: Double get() = parts.sumOf { it.second }
}

/** Seven pill bars. Tap a day to read it; the dashed line is the daily average. The bars grow in once. */
@Composable
fun WeekChart(days: List<DayBar>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalPalette.current
    val max = (days.maxOfOrNull { it.total } ?: 0.0).let { if (it <= 0.0) 1.0 else it }
    val avg = days.sumOf { it.total } / days.size
    val prog = remember { Animatable(0f) }
    val sig = days.map { it.total }
    LaunchedEffect(sig) {
        prog.snapTo(0f)
        prog.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    Column(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(days.size) {
                    detectTapGestures { o ->
                        onSelect((o.x / (size.width.toFloat() / days.size)).toInt().coerceIn(0, days.size - 1))
                    }
                },
        ) {
            val slot = size.width / days.size
            val barW = slot * 0.5f
            val h = size.height - 6.dp.toPx()
            val base = size.height
            drawLine(c.border, Offset(0f, base), Offset(size.width, base), strokeWidth = 1.dp.toPx())
            days.forEachIndexed { i, d ->
                val bh = ((d.total / max).toFloat() * h * prog.value).coerceAtLeast(6.dp.toPx())
                val x = slot * i + (slot - barW) / 2f
                val color = when {
                    d.total <= 0.0 -> c.surface2
                    i == selected -> c.accent
                    else -> c.accent.copy(alpha = 0.32f)
                }
                drawRoundRect(color, Offset(x, base - bh), Size(barW, bh), CornerRadius(barW / 2f, barW / 2f))
            }
            if (avg > 0.0) {
                val y = base - (avg / max).toFloat() * h * prog.value
                drawLine(
                    c.muted.copy(alpha = 0.7f), Offset(0f, y), Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEachIndexed { i, d ->
                Text(
                    d.label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = if (i == selected) c.text else c.muted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

/** One slim bar showing how the week splits between wallets. */
@Composable
fun WalletBar(shares: List<Pair<String, Float>>) {
    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))) {
        shares.forEachIndexed { i, s ->
            Box(Modifier.weight(s.second.coerceAtLeast(0.02f)).fillMaxHeight().background(Brand.color(s.first)))
            if (i < shares.lastIndex) Spacer(Modifier.width(2.dp))
        }
    }
}

/** Shield with a check: the app's promise, drawn once and reused on the pairing and lock screens. */
@Composable
fun ShieldMark(size: Dp = 72.dp) {
    val c = LocalPalette.current
    Canvas(Modifier.size(size)) {
        val w = this.size.minDimension
        val s = w / 72f
        drawCircle(c.accentContainer, radius = w / 2f, center = Offset(w / 2f, w / 2f))
        val shield = Path().apply {
            moveTo(36f * s, 16f * s)
            lineTo(52f * s, 22f * s)
            lineTo(52f * s, 36f * s)
            cubicTo(52f * s, 46f * s, 45f * s, 53f * s, 36f * s, 57f * s)
            cubicTo(27f * s, 53f * s, 20f * s, 46f * s, 20f * s, 36f * s)
            lineTo(20f * s, 22f * s)
            close()
        }
        drawPath(shield, c.accent)
        drawPath(
            Path().apply {
                moveTo(28.5f * s, 36f * s); lineTo(34f * s, 41.5f * s); lineTo(44f * s, 30.5f * s)
            },
            c.onAccent, style = Stroke(width = 3.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Filled check when done, an empty ring when not. */
@Composable
fun CheckDot(done: Boolean, size: Dp = 24.dp) {
    val c = LocalPalette.current
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val mid = Offset(r, r)
        if (done) {
            drawCircle(c.accent, radius = r, center = mid)
            drawPath(
                Path().apply {
                    moveTo(mid.x - 0.42f * r, mid.y + 0.02f * r)
                    lineTo(mid.x - 0.1f * r, mid.y + 0.34f * r)
                    lineTo(mid.x + 0.46f * r, mid.y - 0.3f * r)
                },
                c.onAccent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawCircle(c.muted.copy(alpha = 0.5f), radius = r - 1.dp.toPx(), center = mid, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

/** 60 fine ticks round the mark, every fifth one longer and in the state colour, like an instrument dial. */
@Composable
fun DialTicks(tone: Color, boxSize: Dp = 112.dp) {
    val c = LocalPalette.current
    val minor = c.text.copy(alpha = if (c.dark) 0.16f else 0.14f)
    val major = tone.copy(alpha = 0.6f)
    Canvas(Modifier.size(boxSize)) {
        val outer = this.size.minDimension / 2f - 1.dp.toPx()
        for (i in 0 until 60) {
            val isMajor = i % 5 == 0
            val len = (if (isMajor) 7.dp else 4.dp).toPx()
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            drawLine(
                color = if (isMajor) major else minor,
                start = Offset(center.x + dx * (outer - len), center.y + dy * (outer - len)),
                end = Offset(center.x + dx * outer, center.y + dy * outer),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** A padlock in a soft disc. When [open] the shackle lifts on its right side. */
@Composable
fun LockMark(open: Boolean, boxSize: Dp = 96.dp) {
    val c = LocalPalette.current
    val lift = animateFloatAsState(if (open) 1f else 0f, tween(260, easing = FastOutSlowInEasing), label = "lock-open")
    Canvas(Modifier.size(boxSize)) {
        val w = this.size.minDimension
        val s = w / 96f
        val cx = w / 2f
        drawCircle(c.accentContainer, radius = w / 2f, center = Offset(cx, w / 2f))
        val r = 13f * s
        val bodyTop = 46f * s
        val topY = 34f * s
        val shackle = Path().apply {
            moveTo(cx - r, bodyTop)
            lineTo(cx - r, topY)
            arcTo(Rect(cx - r, topY - r, cx + r, topY + r), 180f, 180f, false)
            lineTo(cx + r, bodyTop - lift.value * 9f * s)
        }
        drawPath(shackle, c.accent, style = Stroke(width = 6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawRoundRect(c.accent, Offset(cx - 20f * s, bodyTop), Size(40f * s, 30f * s), CornerRadius(8f * s, 8f * s))
        drawCircle(c.onAccent, radius = 4f * s, center = Offset(cx, bodyTop + 12f * s))
        drawLine(c.onAccent, Offset(cx, bodyTop + 14f * s), Offset(cx, bodyTop + 21f * s), strokeWidth = 4f * s, cap = StrokeCap.Round)
    }
}
