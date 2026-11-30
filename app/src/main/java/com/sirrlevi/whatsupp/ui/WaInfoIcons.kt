package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Hand-drawn glyphs for the contact info rows and the round switch. Coordinates are reference pixels (1080 px wide
 * screenshot) inside the glyph's own box, scaled by width so they stay crisp at any density.
 */

private const val STROKE = 5.5f

/** Two stacked frames, the front one a folder holding a picture: the "Manage storage" glyph. */
@Composable
internal fun WaStorageIcon(color: Color) {
    Canvas(Modifier.size(62.px, 54.px)) {
        val s = size.width / 62f
        val line = Stroke(STROKE * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val back = Path().apply {
            moveTo(3.5f * s, 13.75f * s)
            lineTo(3.5f * s, 45.5f * s)
            quadraticBezierTo(3.5f * s, 50.75f * s, 8.75f * s, 50.75f * s)
            lineTo(50.5f * s, 50.75f * s)
        }
        drawPath(back, color, style = line)
        val folder = Path().apply {
            moveTo(14.25f * s, 36f * s)
            lineTo(14.25f * s, 6.5f * s)
            quadraticBezierTo(14.25f * s, 3.25f * s, 17.5f * s, 3.25f * s)
            lineTo(27.5f * s, 3.25f * s)
            lineTo(33.75f * s, 8.75f * s)
            lineTo(54f * s, 8.75f * s)
            quadraticBezierTo(58f * s, 8.75f * s, 58f * s, 12.75f * s)
            lineTo(58f * s, 36f * s)
            quadraticBezierTo(58f * s, 40f * s, 54f * s, 40f * s)
            lineTo(18.25f * s, 40f * s)
            quadraticBezierTo(14.25f * s, 40f * s, 14.25f * s, 36f * s)
            close()
        }
        drawPath(folder, color, style = line)
        val mountains = Path().apply {
            moveTo(24.25f * s, 31.25f * s)
            lineTo(29.75f * s, 22.75f * s)
            lineTo(33.75f * s, 27.5f * s)
            lineTo(38.75f * s, 20.5f * s)
            lineTo(48f * s, 31.25f * s)
            close()
        }
        drawPath(mountains, color, style = Fill)
        drawPath(mountains, color, style = Stroke(2f * s, join = StrokeJoin.Round))
    }
}

/** Open dial with a short hand and five dots on the right: the "Disappearing messages" glyph. */
@Composable
internal fun WaDisappearingIcon(color: Color) {
    Canvas(Modifier.size(62.px, 62.px)) {
        val s = size.width / 62f
        val c = Offset(31f * s, 31f * s)
        val r = 24.5f * s
        drawArc(
            color = color,
            startAngle = 88f,
            sweepAngle = 184f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(2 * r, 2 * r),
            style = Stroke(STROKE * s, cap = StrokeCap.Round)
        )
        for (deg in listOf(-59f, -30f, 0f, 30f, 59f)) {
            val a = deg * PI.toFloat() / 180f
            drawCircle(color, radius = 3.5f * s, center = Offset(c.x + r * cos(a), c.y + r * sin(a)))
        }
        // tapered hand from the centre towards the upper right
        val angle = -41f * PI.toFloat() / 180f
        val dx = cos(angle)
        val dy = sin(angle)
        val tip = Offset(c.x + 17.9f * s * dx, c.y + 17.9f * s * dy)
        val nx = -dy
        val ny = dx
        val hand = Path().apply {
            moveTo(c.x + 3.4f * s * nx, c.y + 3.4f * s * ny)
            lineTo(tip.x + 1f * s * nx, tip.y + 1f * s * ny)
            lineTo(tip.x - 1f * s * nx, tip.y - 1f * s * ny)
            lineTo(c.x - 3.4f * s * nx, c.y - 3.4f * s * ny)
            close()
        }
        drawPath(hand, color, style = Fill)
        drawPath(hand, color, style = Stroke(1.6f * s, join = StrokeJoin.Round))
        drawCircle(color, radius = 3.4f * s, center = c)
    }
}

/** Padlock whose body is a speech bubble with two text lines: the "Chat lock" glyph. */
@Composable
internal fun WaChatLockIcon(color: Color) {
    Canvas(Modifier.size(52.px, 62.px)) {
        val s = size.width / 52f
        val line = Stroke(STROKE * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shackle = Path().apply {
            moveTo(13.75f * s, 22f * s)
            lineTo(13.75f * s, 15f * s)
            arcTo(
                Rect(13.75f * s, 2.75f * s, 38.25f * s, 27.25f * s),
                180f, 180f, false
            )
            lineTo(38.25f * s, 22f * s)
        }
        drawPath(shackle, color, style = line)
        val body = Path().apply {
            moveTo(22.5f * s, 54.25f * s)
            lineTo(44.25f * s, 54.25f * s)
            quadraticBezierTo(49.25f * s, 54.25f * s, 49.25f * s, 49.25f * s)
            lineTo(49.25f * s, 26.75f * s)
            quadraticBezierTo(49.25f * s, 21.75f * s, 44.25f * s, 21.75f * s)
            lineTo(7.75f * s, 21.75f * s)
            quadraticBezierTo(2.75f * s, 21.75f * s, 2.75f * s, 26.75f * s)
            lineTo(2.75f * s, 49.25f * s)
            quadraticBezierTo(2.75f * s, 54.25f * s, 7.75f * s, 54.25f * s)
            lineTo(15.5f * s, 54.25f * s)
            lineTo(19f * s, 59.5f * s)
            lineTo(22.5f * s, 54.25f * s)
            close()
        }
        drawPath(body, color, style = line)
        drawLine(color, Offset(13.75f * s, 33.25f * s), Offset(38.75f * s, 33.25f * s), STROKE * s, StrokeCap.Round)
        drawLine(color, Offset(13.75f * s, 43.75f * s), Offset(30.75f * s, 43.75f * s), STROKE * s, StrokeCap.Round)
    }
}

/**
 * The round switch of the info screen: outlined pill, big round thumb. Off shows a dash on the thumb, on fills the pill
 * green and shows a tick.
 */
@Composable
internal fun WaSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    val off = if (p.dark) Color(0xFF6C757A) else p.muted
    val offFill = if (p.dark) Color(0xFF13181C) else p.searchPill
    Canvas(
        modifier
            .size(143.px, 88.px)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        val s = size.width / 143f
        val ring = 6f * s
        val corner = CornerRadius(44f * s, 44f * s)
        if (checked) {
            drawRoundRect(p.green, size = size, cornerRadius = corner)
        } else {
            drawRoundRect(offFill, size = size, cornerRadius = corner)
            drawRoundRect(
                off,
                topLeft = Offset(ring / 2, ring / 2),
                size = Size(size.width - ring, size.height - ring),
                cornerRadius = CornerRadius(41f * s, 41f * s),
                style = Stroke(ring)
            )
        }
        val thumbR = 33f * s
        val cy = size.height / 2f
        val cx = if (checked) size.width - 10.7f * s - thumbR else 10.7f * s + thumbR
        drawCircle(if (checked) p.onGreen else off, radius = thumbR, center = Offset(cx, cy))
        if (checked) {
            drawTick(p.green, Offset(cx, cy), s)
        } else {
            drawLine(
                if (p.dark) Color(0xFF0B1014) else p.topBar,
                Offset(cx - 12.1f * s, cy), Offset(cx + 12.1f * s, cy), 5.3f * s, StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawTick(color: Color, c: Offset, s: Float) {
    val tick = Path().apply {
        moveTo(c.x - 12f * s, c.y + 1f * s)
        lineTo(c.x - 4f * s, c.y + 9f * s)
        lineTo(c.x + 12.5f * s, c.y - 9f * s)
    }
    drawPath(tick, color, style = Stroke(5.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
