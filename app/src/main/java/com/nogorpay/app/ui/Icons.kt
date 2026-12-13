package com.nogorpay.app.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One drawn icon, tinted by the caller. */
@Composable
fun Ico(icon: ImageVector, tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = modifier.size(size))
}

private class Part(val d: String, val filled: Boolean)

private fun line(d: String) = Part(d, false)
private fun solid(d: String) = Part(d, true)

private fun vector(name: String, vararg parts: Part): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    parts.forEach { part ->
        val nodes = PathParser().parsePathString(part.d).toNodes()
        if (part.filled) {
            builder.addPath(pathData = nodes, fill = SolidColor(Color.Black))
        } else {
            builder.addPath(
                pathData = nodes,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }
    return builder.build()
}

private fun circle(cx: Float, cy: Float, r: Float): String =
    "M ${cx - r} $cy A $r $r 0 1 0 ${cx + r} $cy A $r $r 0 1 0 ${cx - r} $cy Z"

private fun box(x: Float, y: Float, w: Float, h: Float, r: Float): String =
    "M ${x + r} $y H ${x + w - r} A $r $r 0 0 1 ${x + w} ${y + r} V ${y + h - r} " +
        "A $r $r 0 0 1 ${x + w - r} ${y + h} H ${x + r} A $r $r 0 0 1 $x ${y + h - r} " +
        "V ${y + r} A $r $r 0 0 1 ${x + r} $y Z"

/** The app's own line icons, drawn on a 24 x 24 grid with a 1.8 stroke and round ends. */
object I {
    val Server by lazy {
        vector(
            "server",
            line(box(3f, 4f, 18f, 7f, 2.5f)), line(box(3f, 13f, 18f, 7f, 2.5f)),
            line("M7 7.5 H7.01"), line("M7 16.5 H7.01"),
        )
    }
    val Sms by lazy {
        vector(
            "sms",
            line("M5 4.5 H19 A2 2 0 0 1 21 6.5 V14.5 A2 2 0 0 1 19 16.5 H10 L6 20 V16.5 H5 A2 2 0 0 1 3 14.5 V6.5 A2 2 0 0 1 5 4.5 Z"),
            line("M7.5 9 H16.5"), line("M7.5 12.5 H13"),
        )
    }
    val Inbox by lazy {
        vector(
            "inbox",
            line("M3 13 L5.8 5.5 A1.5 1.5 0 0 1 7.2 4.5 H16.8 A1.5 1.5 0 0 1 18.2 5.5 L21 13 V18 A2 2 0 0 1 19 20 H5 A2 2 0 0 1 3 18 Z"),
            line("M3 13 H8 L9.5 15.5 H14.5 L16 13 H21"),
        )
    }
    val Battery by lazy {
        vector(
            "battery",
            line(box(3f, 8f, 15.5f, 8f, 1.8f)), line("M21 10.5 V13.5"),
            line("M11.8 9.8 L9.4 12.2 H12.4 L10 14.4"),
        )
    }
    val Clock by lazy {
        vector("clock", line(circle(12f, 12f, 8.5f)), line("M12 7.5 V12 L15 13.8"))
    }
    val Bell by lazy {
        vector(
            "bell",
            line("M6 10 A6 6 0 0 1 18 10 C18 14 19.5 15.5 20 17 H4 C4.5 15.5 6 14 6 10 Z"),
            line("M10 20 A2 2 0 0 0 14 20"),
        )
    }
    val Check by lazy { vector("check", line("M5 12.5 L10 17.5 L19 7.5")) }
    val CircleCheck by lazy {
        vector("circle-check", line(circle(12f, 12f, 8.5f)), line("M8.2 12.4 L10.8 15 L15.8 9.4"))
    }
    val Alert by lazy {
        vector("alert", line("M12 4 L21 19.5 H3 Z"), line("M12 9.8 V13.6"), line("M12 16.7 H12.01"))
    }
    val Lock by lazy {
        vector(
            "lock",
            line(box(5f, 10.5f, 14f, 10f, 2f)), line("M8.5 10.5 V8 A3.5 3.5 0 0 1 15.5 8 V10.5"),
            line("M12 14.5 V16.5"),
        )
    }
    val Key by lazy {
        vector("key", line(circle(8f, 15f, 3.5f)), line("M10.5 12.5 L20 3.5 M17 6.5 L19.5 9"))
    }
    val Shield by lazy {
        vector("shield", line("M12 3 L19.5 6 V11.5 C19.5 16 16.5 19.3 12 21 C7.5 19.3 4.5 16 4.5 11.5 V6 Z"))
    }
    val Phone by lazy {
        vector("phone", line(box(6f, 3f, 12f, 18f, 2f)), line("M10.5 18 H13.5"))
    }
    val Eye by lazy {
        vector(
            "eye",
            line("M2.5 12 C5 7.5 8.3 5.5 12 5.5 C15.7 5.5 19 7.5 21.5 12 C19 16.5 15.7 18.5 12 18.5 C8.3 18.5 5 16.5 2.5 12 Z"),
            line(circle(12f, 12f, 2.6f)),
        )
    }
    val EyeOff by lazy {
        vector(
            "eye-off",
            line("M2.5 12 C5 7.5 8.3 5.5 12 5.5 C15.7 5.5 19 7.5 21.5 12 C19 16.5 15.7 18.5 12 18.5 C8.3 18.5 5 16.5 2.5 12 Z"),
            line(circle(12f, 12f, 2.6f)), line("M4 4 L20 20"),
        )
    }
    val Camera by lazy {
        vector(
            "camera",
            line("M4.5 7.5 H8 L9.5 5.5 H14.5 L16 7.5 H19.5 A1.5 1.5 0 0 1 21 9 V18 A1.5 1.5 0 0 1 19.5 19.5 H4.5 A1.5 1.5 0 0 1 3 18 V9 A1.5 1.5 0 0 1 4.5 7.5 Z"),
            line(circle(12f, 13.2f, 3f)),
        )
    }
    val Vibrate by lazy {
        vector("vibrate", line(box(8f, 4f, 8f, 16f, 1.6f)), line("M4.5 9.5 V14.5"), line("M19.5 9.5 V14.5"))
    }
    val Send by lazy {
        vector("send", line("M12 15.5 V5"), line("M7.5 9.5 L12 5 L16.5 9.5"), line("M5 15 V18.5 H19 V15"))
    }
    val Chevron by lazy { vector("chevron", line("M9.5 5.5 L16 12 L9.5 18.5")) }
    val Back by lazy { vector("back", line("M14.5 5.5 L8 12 L14.5 18.5")) }
    val Refresh by lazy {
        vector("refresh", line("M19.5 12 A7.5 7.5 0 1 1 16.9 6.3"), line("M18 3.5 V7.2 H14.3"))
    }
    val Backspace by lazy {
        vector(
            "backspace",
            line("M9 5.5 H19.5 A1.5 1.5 0 0 1 21 7 V17 A1.5 1.5 0 0 1 19.5 18.5 H9 L3 12 Z"),
            line("M12.5 9.5 L17 14 M17 9.5 L12.5 14"),
        )
    }
    val Fingerprint by lazy {
        vector(
            "fingerprint",
            line("M5 9.5 A8 8 0 0 1 19 9.5"),
            line("M7.5 12.5 V10.5 A4.5 4.5 0 0 1 16.5 10.5 V13 C16.5 16 17.3 17.7 18.2 19"),
            line("M12 11 V13.5 C12 16.5 13 18.7 14.5 20.5"),
            line("M9.2 13 C9.2 16 10 18.4 11 20"),
        )
    }
    val Paste by lazy {
        vector(
            "paste",
            line("M8 5.5 H6.5 A1.5 1.5 0 0 0 5 7 V19 A1.5 1.5 0 0 0 6.5 20.5 H17.5 A1.5 1.5 0 0 0 19 19 V7 A1.5 1.5 0 0 0 17.5 5.5 H16"),
            line(box(8f, 3.5f, 8f, 4f, 1.2f)),
        )
    }
    val Hash by lazy { vector("hash", line("M5 9 H20 M4 15 H19 M10 4 L8 20 M16 4 L14 20")) }
    val Chip by lazy {
        vector(
            "chip",
            line(box(7.5f, 7.5f, 9f, 9f, 1.5f)),
            line("M10 4 V7.5 M14 4 V7.5 M10 16.5 V20 M14 16.5 V20 M4 10 H7.5 M4 14 H7.5 M16.5 10 H20 M16.5 14 H20"),
        )
    }
    val Tag by lazy {
        vector("tag", line("M4 4 H11.5 L20 12.5 L12.5 20 L4 11.5 Z"), line("M8 8 H8.01"))
    }
    val Trash by lazy {
        vector(
            "trash",
            line("M4.5 7 H19.5 M9.5 7 V4.5 H14.5 V7"),
            line("M6.5 7 L7.5 19.5 H16.5 L17.5 7"),
            line("M10.5 10.5 V16 M13.5 10.5 V16"),
        )
    }
    val Power by lazy { vector("power", line("M12 3.5 V11.5"), line("M7.2 6.6 A7.5 7.5 0 1 0 16.8 6.6")) }
    val Pulse by lazy { vector("pulse", line("M3 12 H7 L9.5 6 L14 18 L16.5 12 H21")) }
    val Close by lazy { vector("close", line("M6 6 L18 18 M18 6 L6 18")) }
}
