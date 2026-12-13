package com.nogorpay.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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

@Composable
fun NavIcon(index: Int, tint: Color, selected: Boolean = false) {
    val cut = LocalPalette.current.accentContainer
    Canvas(Modifier.size(24.dp)) {
        val s = size.width / 24f
        val st = Stroke(width = (if (selected) 2.4f else 2f) * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        when (index) {
            0 -> listOf(3f to 3f, 14f to 3f, 3f to 14f, 14f to 14f).forEach { (x, y) ->
                if (selected) drawRoundRect(tint, p(x, y), Size(7f * s, 7f * s), CornerRadius(2f * s), style = Fill)
                else drawRoundRect(tint, p(x, y), Size(7f * s, 7f * s), CornerRadius(2f * s), style = st)
            }
            1 -> drawPath(
                Path().apply {
                    moveTo(3f * s, 12f * s); lineTo(7f * s, 12f * s); lineTo(10f * s, 5f * s)
                    lineTo(14f * s, 19f * s); lineTo(17f * s, 12f * s); lineTo(21f * s, 12f * s)
                },
                tint, style = st,
            )
            2 -> {
                val tray = Path().apply {
                    moveTo(3f * s, 13f * s); lineTo(6f * s, 5f * s); lineTo(18f * s, 5f * s); lineTo(21f * s, 13f * s)
                    lineTo(21f * s, 19f * s); lineTo(3f * s, 19f * s); close()
                }
                if (selected) drawPath(tray, tint, style = Fill)
                drawPath(tray, tint, style = st)
                drawPath(
                    Path().apply {
                        moveTo(3f * s, 13f * s); lineTo(8f * s, 13f * s); lineTo(9.5f * s, 16f * s)
                        lineTo(14.5f * s, 16f * s); lineTo(16f * s, 13f * s); lineTo(21f * s, 13f * s)
                    },
                    if (selected) cut else tint, style = st,
                )
            }
            else -> {
                val w = (if (selected) 2.4f else 2f) * s
                drawLine(tint, p(4f, 7f), p(11f, 7f), strokeWidth = w, cap = StrokeCap.Round)
                drawCircle(tint, radius = 2.5f * s, center = p(14f, 7f), style = st)
                drawLine(tint, p(17f, 7f), p(20f, 7f), strokeWidth = w, cap = StrokeCap.Round)
                drawLine(tint, p(4f, 17f), p(7f, 17f), strokeWidth = w, cap = StrokeCap.Round)
                drawCircle(tint, radius = 2.5f * s, center = p(10f, 17f), style = st)
                drawLine(tint, p(13f, 17f), p(20f, 17f), strokeWidth = w, cap = StrokeCap.Round)
            }
        }
    }
}

/** A check that breathes while the app is listening, or an exclamation when something needs a fix. */
@Composable
fun HeroMark(ok: Boolean, size: Dp = 56.dp) {
    val c = LocalPalette.current
    val fill = if (ok) c.accent else c.bad
    val ink = if (ok) c.onAccent else c.bg
    val tr = rememberInfiniteTransition(label = "listen")
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Canvas(Modifier.size(size)) {
        val half = this.size.minDimension / 2f
        val r = half * 0.64f
        val mid = Offset(half, half)
        if (ok) drawCircle(fill, radius = r + (half - r) * t, center = mid, alpha = 0.30f * (1f - t))
        drawCircle(fill, radius = r, center = mid)
        val sw = 2.6.dp.toPx()
        if (ok) {
            drawPath(
                Path().apply {
                    moveTo(mid.x - 0.40f * r, mid.y + 0.02f * r)
                    lineTo(mid.x - 0.08f * r, mid.y + 0.34f * r)
                    lineTo(mid.x + 0.44f * r, mid.y - 0.30f * r)
                },
                ink, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawLine(ink, Offset(mid.x, mid.y - 0.42f * r), Offset(mid.x, mid.y + 0.10f * r), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(ink, radius = sw * 0.62f, center = Offset(mid.x, mid.y + 0.42f * r))
        }
    }
}

/** The one answer the person opened the app for: is it working? */
@Composable
fun StatusHero(ok: Boolean, title: String, subtitle: String, hint: String?, onClick: (() -> Unit)?) {
    val c = LocalPalette.current
    val container = if (ok) c.accentContainer else c.badContainer
    val onContainer = if (ok) c.onAccentContainer else c.onBadContainer
    val shape = RoundedCornerShape(28.dp)
    Surface(
        shape = shape,
        color = container,
        modifier = Modifier.fillMaxWidth().clip(shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            HeroMark(ok)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = onContainer)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = onContainer.copy(alpha = 0.82f))
                if (hint != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(hint, style = MaterialTheme.typography.labelLarge, color = onContainer)
                }
            }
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

@Composable
fun RowScope.Stat(value: String, label: String) {
    Column(Modifier.weight(1f)) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
        Text(label, color = LocalPalette.current.muted, style = MaterialTheme.typography.bodySmall)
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

@Composable
fun TrustLine(title: String, body: String) {
    val c = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
        CheckDot(true)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(body, color = c.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
