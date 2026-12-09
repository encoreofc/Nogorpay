package com.nogorpay.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nogorpay.app.core.Protocol

object Brand {
    /** Wallet colours, used only to tell providers apart (chart segments, logo fallback). */
    fun color(gateway: String): Color = when (gateway) {
        "bkash" -> Color(0xFFE2136E)
        "nagad" -> Color(0xFFF26B21)
        "rocket" -> Color(0xFF8C3494)
        else -> Color(0xFF8DB5A6)
    }
}

/**
 * The wallet's own logo. Drop the official files into res/drawable as
 * logo_bkash, logo_nagad and logo_rocket (png, webp or xml) and they are picked up with no code change.
 * Until a file exists, a plain brand-coloured tile with the initial is shown instead.
 */
@Composable
fun ProviderMark(gateway: String, size: Dp = 40.dp) {
    val context = LocalContext.current
    val res = remember(gateway) { context.resources.getIdentifier("logo_$gateway", "drawable", context.packageName) }
    val shape = RoundedCornerShape(size / 4)
    if (res != 0) {
        Image(
            painter = painterResource(res),
            contentDescription = Protocol.gatewayName(gateway),
            modifier = Modifier.size(size).clip(shape),
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(Modifier.size(size).clip(shape).background(Brand.color(gateway)), contentAlignment = Alignment.Center) {
            Text(Protocol.gatewayName(gateway).take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun NavIcon(index: Int, tint: Color) {
    Canvas(Modifier.size(24.dp)) {
        val s = size.width / 24f
        val st = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        when (index) {
            0 -> listOf(3f to 3f, 14f to 3f, 3f to 14f, 14f to 14f).forEach { (x, y) ->
                drawRoundRect(tint, p(x, y), Size(7f * s, 7f * s), CornerRadius(2f * s), style = st)
            }
            1 -> drawPath(
                Path().apply {
                    moveTo(3f * s, 12f * s); lineTo(7f * s, 12f * s); lineTo(10f * s, 5f * s)
                    lineTo(14f * s, 19f * s); lineTo(17f * s, 12f * s); lineTo(21f * s, 12f * s)
                },
                tint, style = st,
            )
            2 -> {
                drawPath(
                    Path().apply {
                        moveTo(3f * s, 13f * s); lineTo(6f * s, 5f * s); lineTo(18f * s, 5f * s); lineTo(21f * s, 13f * s)
                        lineTo(21f * s, 19f * s); lineTo(3f * s, 19f * s); close()
                    },
                    tint, style = st,
                )
                drawPath(
                    Path().apply {
                        moveTo(3f * s, 13f * s); lineTo(8f * s, 13f * s); lineTo(9.5f * s, 16f * s)
                        lineTo(14.5f * s, 16f * s); lineTo(16f * s, 13f * s); lineTo(21f * s, 13f * s)
                    },
                    tint, style = st,
                )
            }
            else -> {
                val w = 2f * s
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

@Composable
fun StatusPill(text: String, tone: Tone) {
    val c = LocalPalette.current
    val col = toneColor(tone)
    val pulse = rememberInfiniteTransition(label = "pulse")
    val a by pulse.animateFloat(1f, 0.3f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.surface).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(col.copy(alpha = if (tone == Tone.Ok) a else 1f)))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

class DayBar(val label: String, val parts: List<Pair<String, Double>>, val today: Boolean) {
    val total: Double get() = parts.sumOf { it.second }
}

/** Seven days, stacked by wallet. Today is solid, earlier days are softer. */
@Composable
fun WeekChart(days: List<DayBar>) {
    val c = LocalPalette.current
    val max = (days.maxOfOrNull { it.total } ?: 0.0).let { if (it <= 0.0) 1.0 else it }
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / days.size
            val barW = slot * 0.46f
            val gap = 2.dp.toPx()
            listOf(0f, 0.5f, 1f).forEach { f ->
                val y = size.height - (size.height - 1.dp.toPx()) * f
                drawLine(c.border, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            days.forEachIndexed { i, day ->
                val x = slot * i + (slot - barW) / 2f
                val alpha = if (day.today) 1f else 0.55f
                if (day.total <= 0.0) {
                    drawRoundRect(c.surface2, Offset(x, size.height - 4.dp.toPx()), Size(barW, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                } else {
                    var y = size.height
                    day.parts.forEach { (g, v) ->
                        val h = ((v / max).toFloat() * (size.height - 4.dp.toPx())).coerceAtLeast(3.dp.toPx())
                        drawRoundRect(Brand.color(g), Offset(x, y - h), Size(barW, h - gap), CornerRadius(barW / 4f), alpha = alpha)
                        y -= h
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(
                    d.label,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = if (d.today) c.text else c.muted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (d.today) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun Legend(gateways: List<String>) {
    val c = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        gateways.forEach { g ->
            Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.color(g)))
            Spacer(Modifier.width(6.dp))
            Text(Protocol.gatewayName(g), color = c.muted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(16.dp))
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
