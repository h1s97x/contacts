package com.zenkit.contacts.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AppIconKind {
    Back,
    Plus,
    Search,
    Close,
    Star,
    StarFilled,
    Phone,
    Message,
    Edit,
    Delete,
    Email,
    Location,
    Birthday,
    Note,
    ChevronRight,
    ChevronDown,
    Settings,
    Person,
    Check,
    Share,
    More,
    Import,
    Export,
    DialPad,
    CallIncoming,
    CallOutgoing,
    CallMissed,
    QrCode,
    Emergency,
    Medical,
    SimCard,
    Merge,
    Privacy,
    Info,
    Backspace,
    Group,
}

@Composable
fun AppIcon(
    kind: AppIconKind,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color,
    strokeWidth: Dp = 2.dp,
) {
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(
        modifier = modifier
            .size(24.dp)
            .then(semanticsModifier),
    ) {
        val scale = size.minDimension / 24f
        val stroke = strokeWidth.toPx()
        fun pt(x: Float, y: Float) = Offset(x * scale, y * scale)
        val lineStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            AppIconKind.Back -> {
                val path = Path().apply {
                    moveTo(14.5f * scale, 5f * scale)
                    lineTo(7.5f * scale, 12f * scale)
                    lineTo(14.5f * scale, 19f * scale)
                }
                drawPath(path, color = tint, style = lineStyle)
            }

            AppIconKind.Plus -> {
                drawLine(tint, pt(12f, 5f), pt(12f, 19f), stroke, StrokeCap.Round)
                drawLine(tint, pt(5f, 12f), pt(19f, 12f), stroke, StrokeCap.Round)
            }

            AppIconKind.Search -> {
                drawCircle(tint, radius = 6f * scale, center = pt(10.5f, 10.5f), style = lineStyle)
                drawLine(tint, pt(15.1f, 15.1f), pt(19.3f, 19.3f), stroke, StrokeCap.Round)
            }

            AppIconKind.Close -> {
                drawLine(tint, pt(6f, 6f), pt(18f, 18f), stroke, StrokeCap.Round)
                drawLine(tint, pt(18f, 6f), pt(6f, 18f), stroke, StrokeCap.Round)
            }

            AppIconKind.Star, AppIconKind.StarFilled -> {
                val path = starPath(scale)
                if (kind == AppIconKind.StarFilled) {
                    drawPath(path, color = tint)
                } else {
                    drawPath(path, color = tint, style = lineStyle)
                }
            }

            AppIconKind.Phone -> {
                val path = Path().apply {
                    moveTo(8.4f * scale, 3.8f * scale)
                    lineTo(5.6f * scale, 3.8f * scale)
                    cubicTo(4.6f * scale, 3.8f * scale, 3.8f * scale, 4.6f * scale, 3.8f * scale, 5.6f * scale)
                    cubicTo(3.8f * scale, 13.7f * scale, 10.3f * scale, 20.2f * scale, 18.4f * scale, 20.2f * scale)
                    cubicTo(19.4f * scale, 20.2f * scale, 20.2f * scale, 19.4f * scale, 20.2f * scale, 18.4f * scale)
                    lineTo(20.2f * scale, 15.6f * scale)
                    lineTo(16.0f * scale, 14.6f * scale)
                    lineTo(14.2f * scale, 16.4f * scale)
                    cubicTo(12.2f * scale, 15.4f * scale, 10.6f * scale, 13.8f * scale, 9.6f * scale, 11.8f * scale)
                    lineTo(11.4f * scale, 10.0f * scale)
                    close()
                }
                drawPath(path, color = tint)
            }

            AppIconKind.Message -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3.5f, 4.5f),
                    size = Size(17f * scale, 12.5f * scale),
                    cornerRadius = CornerRadius(3.2f * scale, 3.2f * scale),
                )
                val tail = Path().apply {
                    moveTo(7f * scale, 16f * scale)
                    lineTo(7f * scale, 20.2f * scale)
                    lineTo(11.4f * scale, 16f * scale)
                    close()
                }
                drawPath(tail, color = tint)
            }

            AppIconKind.Edit -> {
                val body = Path().apply {
                    moveTo(5f * scale, 19f * scale)
                    lineTo(6.2f * scale, 14.4f * scale)
                    lineTo(15.2f * scale, 5.4f * scale)
                    lineTo(18.6f * scale, 8.8f * scale)
                    lineTo(9.6f * scale, 17.8f * scale)
                    close()
                }
                drawPath(body, color = tint, style = lineStyle)
                drawLine(tint, pt(13f, 7.6f), pt(16.4f, 11f), stroke, StrokeCap.Round)
            }

            AppIconKind.Delete -> {
                drawLine(tint, pt(5f, 7f), pt(19f, 7f), stroke, StrokeCap.Round)
                val handle = Path().apply {
                    moveTo(9.5f * scale, 7f * scale)
                    lineTo(9.5f * scale, 5.4f * scale)
                    cubicTo(9.5f * scale, 4.6f * scale, 10.1f * scale, 4f * scale, 10.9f * scale, 4f * scale)
                    lineTo(13.1f * scale, 4f * scale)
                    cubicTo(13.9f * scale, 4f * scale, 14.5f * scale, 4.6f * scale, 14.5f * scale, 5.4f * scale)
                    lineTo(14.5f * scale, 7f * scale)
                }
                drawPath(handle, color = tint, style = lineStyle)
                val bin = Path().apply {
                    moveTo(6.5f * scale, 7f * scale)
                    lineTo(7.4f * scale, 18.6f * scale)
                    cubicTo(7.45f * scale, 19.4f * scale, 8.1f * scale, 20f * scale, 8.9f * scale, 20f * scale)
                    lineTo(15.1f * scale, 20f * scale)
                    cubicTo(15.9f * scale, 20f * scale, 16.55f * scale, 19.4f * scale, 16.6f * scale, 18.6f * scale)
                    lineTo(17.5f * scale, 7f * scale)
                }
                drawPath(bin, color = tint, style = lineStyle)
                drawLine(tint, pt(10f, 10.5f), pt(10f, 16.2f), stroke, StrokeCap.Round)
                drawLine(tint, pt(14f, 10.5f), pt(14f, 16.2f), stroke, StrokeCap.Round)
            }

            AppIconKind.Email -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3.2f, 5.4f),
                    size = Size(17.6f * scale, 13.2f * scale),
                    cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale),
                    style = lineStyle,
                )
                val flap = Path().apply {
                    moveTo(4.4f * scale, 7.4f * scale)
                    lineTo(12f * scale, 13f * scale)
                    lineTo(19.6f * scale, 7.4f * scale)
                }
                drawPath(flap, color = tint, style = lineStyle)
            }

            AppIconKind.Location -> {
                drawCircle(tint, radius = 3f * scale, center = pt(12f, 10f), style = lineStyle)
                val pin = Path().apply {
                    moveTo(6.6f * scale, 14f * scale)
                    cubicTo(7.3f * scale, 15.8f * scale, 12f * scale, 21f * scale, 12f * scale, 21f * scale)
                    cubicTo(12f * scale, 21f * scale, 16.7f * scale, 15.8f * scale, 17.4f * scale, 14f * scale)
                }
                drawPath(pin, color = tint, style = lineStyle)
                drawCircle(tint, radius = 6.3f * scale, center = pt(12f, 10f), style = lineStyle)
            }

            AppIconKind.Birthday -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(4.8f, 10.2f),
                    size = Size(14.4f * scale, 9.6f * scale),
                    cornerRadius = CornerRadius(1.6f * scale, 1.6f * scale),
                    style = lineStyle,
                )
                drawLine(tint, pt(3.6f, 7.4f), pt(20.4f, 7.4f), stroke, StrokeCap.Round)
                drawLine(tint, pt(12f, 10.2f), pt(12f, 7.4f), stroke, StrokeCap.Round)
                drawCircle(tint, radius = 1.7f * scale, center = pt(9.4f, 5.2f), style = lineStyle)
                drawCircle(tint, radius = 1.7f * scale, center = pt(14.6f, 5.2f), style = lineStyle)
            }

            AppIconKind.Note -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(5f, 3.8f),
                    size = Size(14f * scale, 16.4f * scale),
                    cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale),
                    style = lineStyle,
                )
                drawLine(tint, pt(8.5f, 8.4f), pt(15.5f, 8.4f), stroke, StrokeCap.Round)
                drawLine(tint, pt(8.5f, 12f), pt(15.5f, 12f), stroke, StrokeCap.Round)
                drawLine(tint, pt(8.5f, 15.6f), pt(12.8f, 15.6f), stroke, StrokeCap.Round)
            }

            AppIconKind.ChevronRight -> {
                val path = Path().apply {
                    moveTo(9.5f * scale, 5.5f * scale)
                    lineTo(15.8f * scale, 12f * scale)
                    lineTo(9.5f * scale, 18.5f * scale)
                }
                drawPath(path, color = tint, style = lineStyle)
            }

            AppIconKind.ChevronDown -> {
                val path = Path().apply {
                    moveTo(5.5f * scale, 9f * scale)
                    lineTo(12f * scale, 15.3f * scale)
                    lineTo(18.5f * scale, 9f * scale)
                }
                drawPath(path, color = tint, style = lineStyle)
            }

            AppIconKind.Settings -> {
                drawCircle(tint, radius = 3f * scale, center = pt(12f, 12f), style = lineStyle)
                for (i in 0 until 8) {
                    val angle = i * PI / 4.0
                    val c = cos(angle).toFloat()
                    val s = sin(angle).toFloat()
                    drawLine(
                        tint,
                        pt(12f + c * 6.2f, 12f + s * 6.2f),
                        pt(12f + c * 8.4f, 12f + s * 8.4f),
                        stroke,
                        StrokeCap.Round,
                    )
                }
            }

            AppIconKind.Person -> {
                drawCircle(tint, radius = 3.6f * scale, center = pt(12f, 8f), style = lineStyle)
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = pt(4.6f, 13.6f),
                    size = Size(14.8f * scale, 14.8f * scale),
                    style = lineStyle,
                )
            }

            AppIconKind.Check -> {
                val path = Path().apply {
                    moveTo(5f * scale, 12.5f * scale)
                    lineTo(10f * scale, 17.5f * scale)
                    lineTo(19f * scale, 7.5f * scale)
                }
                drawPath(path, color = tint, style = lineStyle)
            }

            AppIconKind.Share -> {
                drawLine(tint, pt(8.5f, 10.9f), pt(15.5f, 6.8f), stroke, StrokeCap.Round)
                drawLine(tint, pt(8.5f, 13.1f), pt(15.5f, 17.2f), stroke, StrokeCap.Round)
                drawCircle(tint, radius = 2.4f * scale, center = pt(17.6f, 5.4f), style = lineStyle)
                drawCircle(tint, radius = 2.4f * scale, center = pt(6.4f, 12f), style = lineStyle)
                drawCircle(tint, radius = 2.4f * scale, center = pt(17.6f, 18.6f), style = lineStyle)
            }

            AppIconKind.More -> {
                drawCircle(tint, radius = 1.8f * scale, center = pt(6f, 12f))
                drawCircle(tint, radius = 1.8f * scale, center = pt(12f, 12f))
                drawCircle(tint, radius = 1.8f * scale, center = pt(18f, 12f))
            }

            AppIconKind.Import -> {
                drawLine(tint, pt(12f, 4f), pt(12f, 14.6f), stroke, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(7.4f * scale, 10.2f * scale)
                    lineTo(12f * scale, 14.8f * scale)
                    lineTo(16.6f * scale, 10.2f * scale)
                }
                drawPath(arrow, color = tint, style = lineStyle)
                drawPath(trayPath(scale), color = tint, style = lineStyle)
            }

            AppIconKind.Export -> {
                drawLine(tint, pt(12f, 15.2f), pt(12f, 4.6f), stroke, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(7.4f * scale, 9f * scale)
                    lineTo(12f * scale, 4.4f * scale)
                    lineTo(16.6f * scale, 9f * scale)
                }
                drawPath(arrow, color = tint, style = lineStyle)
                drawPath(trayPath(scale), color = tint, style = lineStyle)
            }

            AppIconKind.DialPad -> {
                val xs = floatArrayOf(6.5f, 12f, 17.5f)
                val ys = floatArrayOf(6f, 12f, 18f)
                ys.forEach { y ->
                    xs.forEach { x -> drawCircle(tint, radius = 1.5f * scale, center = pt(x, y)) }
                }
            }

            AppIconKind.CallIncoming, AppIconKind.CallOutgoing, AppIconKind.CallMissed -> {
                val receiver = Path().apply {
                    moveTo(5.4f * scale, 4.4f * scale)
                    lineTo(3.8f * scale, 6f * scale)
                    cubicTo(3.8f * scale, 12.6f * scale, 9f * scale, 17.8f * scale, 15.6f * scale, 17.8f * scale)
                    lineTo(17.2f * scale, 16.2f * scale)
                    lineTo(17.2f * scale, 13.4f * scale)
                    lineTo(13.6f * scale, 12.4f * scale)
                    lineTo(12f * scale, 14f * scale)
                    cubicTo(10.3f * scale, 13.2f * scale, 9f * scale, 11.9f * scale, 8.2f * scale, 10.2f * scale)
                    lineTo(9.8f * scale, 8.6f * scale)
                    lineTo(8.8f * scale, 5f * scale)
                    close()
                }
                drawPath(receiver, color = tint)
                if (kind == AppIconKind.CallIncoming) {
                    drawLine(tint, pt(15f, 9f), pt(20f, 14f), stroke, StrokeCap.Round)
                    val head = Path().apply {
                        moveTo(20f * scale, 9.6f * scale)
                        lineTo(20f * scale, 14f * scale)
                        lineTo(15.6f * scale, 14f * scale)
                    }
                    drawPath(head, color = tint, style = lineStyle)
                } else if (kind == AppIconKind.CallOutgoing) {
                    drawLine(tint, pt(15f, 14f), pt(20f, 9f), stroke, StrokeCap.Round)
                    val head = Path().apply {
                        moveTo(15.4f * scale, 9f * scale)
                        lineTo(20f * scale, 9f * scale)
                        lineTo(20f * scale, 13.6f * scale)
                    }
                    drawPath(head, color = tint, style = lineStyle)
                } else {
                    drawLine(tint, pt(15f, 9f), pt(20f, 14f), stroke, StrokeCap.Round)
                    drawLine(tint, pt(20f, 9f), pt(15f, 14f), stroke, StrokeCap.Round)
                }
            }

            AppIconKind.QrCode -> {
                fun corner(x: Float, y: Float) {
                    drawRect(tint, topLeft = pt(x, y), size = Size(6.4f * scale, 6.4f * scale), style = lineStyle)
                    drawRect(tint, topLeft = pt(x + 2f, y + 2f), size = Size(2.4f * scale, 2.4f * scale))
                }
                corner(4f, 4f)
                corner(13.6f, 4f)
                corner(4f, 13.6f)
                drawRect(tint, topLeft = pt(14f, 14f), size = Size(2.4f * scale, 2.4f * scale))
                drawRect(tint, topLeft = pt(17.6f, 14f), size = Size(2.4f * scale, 2.4f * scale))
                drawRect(tint, topLeft = pt(14f, 17.6f), size = Size(2.4f * scale, 2.4f * scale))
                drawRect(tint, topLeft = pt(18f, 18f), size = Size(2f * scale, 2f * scale))
            }

            AppIconKind.Emergency -> {
                drawCircle(tint, radius = 8.2f * scale, center = pt(12f, 12f), style = lineStyle)
                drawLine(tint, pt(12f, 7.4f), pt(12f, 16.6f), stroke, StrokeCap.Round)
                drawLine(tint, pt(7.4f, 12f), pt(16.6f, 12f), stroke, StrokeCap.Round)
            }

            AppIconKind.Medical -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(4f, 6f),
                    size = Size(16f * scale, 13.2f * scale),
                    cornerRadius = CornerRadius(2.6f * scale, 2.6f * scale),
                    style = lineStyle,
                )
                drawLine(tint, pt(9.2f, 6f), pt(9.2f, 4.2f), stroke, StrokeCap.Round)
                drawLine(tint, pt(14.8f, 6f), pt(14.8f, 4.2f), stroke, StrokeCap.Round)
                drawLine(tint, pt(12f, 9.4f), pt(12f, 15.8f), stroke, StrokeCap.Round)
                drawLine(tint, pt(8.8f, 12.6f), pt(15.2f, 12.6f), stroke, StrokeCap.Round)
            }

            AppIconKind.SimCard -> {
                val outline = Path().apply {
                    moveTo(6.4f * scale, 3.8f * scale)
                    lineTo(14.2f * scale, 3.8f * scale)
                    lineTo(19f * scale, 8.6f * scale)
                    lineTo(19f * scale, 20.2f * scale)
                    lineTo(6.4f * scale, 20.2f * scale)
                    close()
                }
                drawPath(outline, color = tint, style = lineStyle)
                drawRoundRect(
                    color = tint,
                    topLeft = pt(9f, 11.6f),
                    size = Size(7.4f * scale, 5.4f * scale),
                    cornerRadius = CornerRadius(1.2f * scale, 1.2f * scale),
                    style = lineStyle,
                )
            }

            AppIconKind.Merge -> {
                val left = Path().apply {
                    moveTo(5f * scale, 5f * scale)
                    lineTo(12f * scale, 12f * scale)
                    lineTo(5f * scale, 19f * scale)
                }
                val right = Path().apply {
                    moveTo(19f * scale, 5f * scale)
                    lineTo(12f * scale, 12f * scale)
                    lineTo(19f * scale, 19f * scale)
                }
                drawPath(left, color = tint, style = lineStyle)
                drawPath(right, color = tint, style = lineStyle)
            }

            AppIconKind.Privacy -> {
                val shield = Path().apply {
                    moveTo(12f * scale, 3.6f * scale)
                    lineTo(19f * scale, 6.2f * scale)
                    lineTo(19f * scale, 11.6f * scale)
                    cubicTo(19f * scale, 16f * scale, 16f * scale, 19f * scale, 12f * scale, 20.6f * scale)
                    cubicTo(8f * scale, 19f * scale, 5f * scale, 16f * scale, 5f * scale, 11.6f * scale)
                    lineTo(5f * scale, 6.2f * scale)
                    close()
                }
                drawPath(shield, color = tint, style = lineStyle)
                val check = Path().apply {
                    moveTo(8.8f * scale, 12f * scale)
                    lineTo(11.2f * scale, 14.4f * scale)
                    lineTo(15.4f * scale, 9.8f * scale)
                }
                drawPath(check, color = tint, style = lineStyle)
            }

            AppIconKind.Info -> {
                drawCircle(tint, radius = 8.4f * scale, center = pt(12f, 12f), style = lineStyle)
                drawCircle(tint, radius = 1f * scale, center = pt(12f, 8f))
                drawLine(tint, pt(12f, 11f), pt(12f, 16.4f), stroke, StrokeCap.Round)
            }

            AppIconKind.Backspace -> {
                val body = Path().apply {
                    moveTo(8.4f * scale, 5.4f * scale)
                    lineTo(19.6f * scale, 5.4f * scale)
                    lineTo(19.6f * scale, 18.6f * scale)
                    lineTo(8.4f * scale, 18.6f * scale)
                    lineTo(3.4f * scale, 12f * scale)
                    close()
                }
                drawPath(body, color = tint, style = lineStyle)
                drawLine(tint, pt(10.4f, 9.2f), pt(15.4f, 14.8f), stroke, StrokeCap.Round)
                drawLine(tint, pt(15.4f, 9.2f), pt(10.4f, 14.8f), stroke, StrokeCap.Round)
            }

            AppIconKind.Group -> {
                drawCircle(tint, radius = 3f * scale, center = pt(9f, 8.2f), style = lineStyle)
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = pt(2.4f, 12.8f),
                    size = Size(13.2f * scale, 13.2f * scale),
                    style = lineStyle,
                )
                drawCircle(tint, radius = 2.6f * scale, center = pt(16.4f, 9.4f), style = lineStyle)
                val tail = Path().apply {
                    moveTo(16.4f * scale, 13.8f * scale)
                    cubicTo(19.6f * scale, 13.8f * scale, 21.6f * scale, 16f * scale, 21.6f * scale, 19f * scale)
                }
                drawPath(tail, color = tint, style = lineStyle)
            }
        }
    }
}

/** 导出 / 导入图标共用的底部托盘。 */
private fun trayPath(scale: Float): Path = Path().apply {
    moveTo(4.5f * scale, 15.2f * scale)
    lineTo(4.5f * scale, 18f * scale)
    cubicTo(4.5f * scale, 19.1f * scale, 5.4f * scale, 20f * scale, 6.5f * scale, 20f * scale)
    lineTo(17.5f * scale, 20f * scale)
    cubicTo(18.6f * scale, 20f * scale, 19.5f * scale, 19.1f * scale, 19.5f * scale, 18f * scale)
    lineTo(19.5f * scale, 15.2f * scale)
}

private fun starPath(scale: Float): Path {
    val cx = 12f
    val cy = 12.4f
    val outer = 8.6f
    val inner = 3.9f
    val path = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = (-90.0 + i * 36.0) * PI / 180.0
        val x = (cx + radius * cos(angle)).toFloat() * scale
        val y = (cy + radius * sin(angle)).toFloat() * scale
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
