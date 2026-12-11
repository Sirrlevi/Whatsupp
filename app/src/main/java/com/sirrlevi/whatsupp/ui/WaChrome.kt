package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Height of the chat toolbar below the status bar, in reference pixels. */
internal const val TOP_BAR_HEIGHT = 154f

@Composable
private fun BoxScope.BarIcon(centerX: Float, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .align(Alignment.CenterStart)
            .offset(x = (centerX - 66f).px)
            .size(132.px)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** The video-call glyph: rounded outline with a small solid lens on the right. */
@Composable
internal fun WaVideoGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(56.px, 44.px)) {
        val s = size.width / 56f
        drawRoundRect(
            color,
            topLeft = Offset(3f * s, 3f * s),
            size = Size(39f * s, 38f * s),
            cornerRadius = CornerRadius(5f * s, 5f * s),
            style = Stroke(width = 6f * s)
        )
        val lens = Path().apply {
            moveTo(45.5f * s, 21.5f * s)
            lineTo(54f * s, 10.3f * s)
            lineTo(54f * s, 32.7f * s)
            close()
        }
        drawPath(lens, color, style = Fill)
        drawPath(lens, color, style = Stroke(width = 3f * s, join = StrokeJoin.Round))
    }
}

/** Chat toolbar: back arrow, round picture, name (and optional status line), video, call and the three-dot menu. */
@Composable
internal fun WaTopBar(
    name: String,
    subtitle: String?,
    onBack: () -> Unit,
    onProfile: () -> Unit,
    onVideo: () -> Unit,
    onCall: () -> Unit,
    onMore: () -> Unit,
    avatar: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    menu: @Composable () -> Unit = {}
) {
    val p = LocalWaPalette.current
    Box(modifier.fillMaxWidth().height(TOP_BAR_HEIGHT.px).background(p.topBar)) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = 120.px)
                .width(600.px)
                .height(TOP_BAR_HEIGHT.px)
                .clickable(onClick = onProfile)
        )
        BarIcon(65.5f, onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = p.icon, modifier = Modifier.size(66.px))
        }
        avatar(Modifier.align(Alignment.CenterStart).offset(x = 143.px).size(99.px).clip(CircleShape))
        Column(
            Modifier.align(Alignment.CenterStart).offset(x = 274.8.px).width(440.px)
        ) {
            WaEmojiText(
                name,
                style = WaText.topBarName.copy(color = p.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                WaEmojiText(
                    subtitle,
                    style = WaText.topBarStatus.copy(color = p.secondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        BarIcon(770.5f, onVideo) { WaVideoGlyph(p.icon) }
        BarIcon(902.5f, onCall) {
            Icon(Icons.Outlined.Call, contentDescription = "Call", tint = p.icon, modifier = Modifier.size(66.px))
        }
        BarIcon(1018.5f, onMore) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = p.icon, modifier = Modifier.size(66.px))
        }
        Box(Modifier.align(Alignment.TopEnd)) { menu() }
    }
}

// Message box geometry measured on the reference screenshot (reference pixels, relative to the box's top-left corner).
private const val INPUT_PILL_X = 22f
private const val INPUT_PILL_W = 878f
private const val INPUT_MIC_X = 922f
private const val INPUT_MIC_Y = -1.9f

/**
 * Message box: a rounded pill with the emoji button, the text field, paperclip, rupee and camera icons, and the
 * round green button that is a microphone while the box is empty and a send arrow while there is text.
 */
@Composable
internal fun WaInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onEmoji: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    attachMenu: @Composable () -> Unit = {}
) {
    val p = LocalWaPalette.current
    val empty = value.isEmpty()
    Box(modifier.fillMaxWidth().height(145.px)) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(x = INPUT_PILL_X.px, y = 0.px)
                .width(INPUT_PILL_W.px)
                .height(134.px)
                .drawBehind {
                    // The pill is 133 px high and starts one pixel below the top of this 134 px frame, which is
                    // what the icons and the text are centred in.
                    val s = density / REFERENCE_DENSITY
                    drawRoundRect(
                        p.pill,
                        topLeft = Offset(0f, 1f * s),
                        size = Size(INPUT_PILL_W * s, 133f * s),
                        cornerRadius = CornerRadius(66.5f * s)
                    )
                }
        ) {
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = (88f - INPUT_PILL_X - 33f).px).size(66.px).clip(CircleShape).clickable(onClick = onEmoji),
                contentAlignment = Alignment.Center
            ) {
                WaStickerIcon(p.secondary)
            }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (153.5f - INPUT_PILL_X).px)
                    .width((if (empty) 330f else 560f).px)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = WaText.input.copy(color = p.text),
                    cursorBrush = SolidColor(p.green),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().align(Alignment.CenterStart),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (empty) BasicText("Message", style = WaText.input.copy(color = p.secondary))
                            inner()
                        }
                    }
                )
            }
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = (569.2f - INPUT_PILL_X - 33f).px).size(66.px).clip(CircleShape).clickable(onClick = onAttach),
                contentAlignment = Alignment.Center
            ) {
                attachMenu()
                WaPaperclipIcon(p.secondary)
            }
            if (empty) {
                Box(
                    Modifier.align(Alignment.CenterStart).offset(x = (701.8f - INPUT_PILL_X - 33f).px).size(66.px),
                    contentAlignment = Alignment.Center
                ) { WaRupeeIcon(p.secondary) }
                Box(
                    Modifier.align(Alignment.CenterStart).offset(x = (834.2f - INPUT_PILL_X - 33f).px).size(66.px).clip(CircleShape).clickable(onClick = onCamera),
                    contentAlignment = Alignment.Center
                ) { WaCameraIcon(p.secondary) }
            }
        }
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(x = INPUT_MIC_X.px, y = INPUT_MIC_Y.px)
                .size(132.px)
                .clip(CircleShape)
                .background(p.green)
                .clickable(onClick = onAction),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (empty) Icons.Filled.Mic else Icons.AutoMirrored.Filled.Send,
                contentDescription = if (empty) "Voice message" else "Send",
                tint = p.onGreen,
                modifier = Modifier.size(66.px)
            )
        }
    }
}

/** Round scroll button with the unread badge: down arrow by default, up arrow with [up]. A long press is optional. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun WaScrollFab(
    unread: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    up: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    contentDescription: String = if (up) "Scroll to first message" else "Scroll to latest"
) {
    val p = LocalWaPalette.current
    Box(modifier.size(121.px, 116.px)) {
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(88.px)
                .shadow(6.px, CircleShape)
                .clip(CircleShape)
                .background(p.fab)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (up) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown,
                contentDescription = contentDescription,
                tint = p.fabIcon,
                modifier = Modifier.size(60.px)
            )
        }
        if (unread > 0) {
            Box(
                Modifier.align(Alignment.TopStart).size(56.px).background(p.green, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                BasicText(unread.toString(), style = WaText.time.copy(color = p.onGreen))
            }
        }
    }
}

/** Date label between days of messages. */
@Composable
internal fun WaDateChip(label: String, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    // Rounded label with air above it (the bubble before it must not touch it) and the usual gap below.
    Box(modifier.fillMaxWidth().padding(top = 21.px), contentAlignment = Alignment.Center) {
        Box(
            Modifier.height(66.px).clip(RoundedCornerShape(19.px)).background(p.dateChip).padding(horizontal = 25.px),
            contentAlignment = Alignment.Center
        ) {
            BasicText(label, style = WaText.dateChip.copy(color = p.dateChipText), maxLines = 1, softWrap = false)
        }
    }
}

/**
 * Original doodle wallpaper (not WhatsApp's artwork): a dense, hand-drawn-looking pattern of faint outline icons
 * (everyday objects drawn here from scratch) with small rings, dots and diamonds between them, on a dark or light
 * base. Ink colour, stroke weight and how much of the screen the ink covers follow the reference screenshots.
 * The pattern is deterministic so it never shifts between frames.
 */
@Composable
internal fun WaDoodleWallpaper(modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Canvas(modifier.fillMaxSize().clipToBounds().background(p.wallpaper)) {
        val s = density / REFERENCE_DENSITY
        val cellW = DOODLE_CELL_W * s
        val rowH = DOODLE_ROW_H * s
        val stroke = Stroke(width = DOODLE_STROKE * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        var row = 0
        var y = 30f * s
        while (y < size.height + rowH) {
            var col = 0
            var x = (if (row % 2 == 0) 30f else 30f + DOODLE_CELL_W / 2f) * s
            while (x < size.width + cellW) {
                val h = abs(row * 7919 + col * 104729 + 13) % 9973
                val centre = Offset(x + (((h % 31) - 15) * s), y + ((((h / 31) % 31) - 15) * s))
                val radius = (DOODLE_ICON_R + (h % 5) * 2f) * s
                val tilt = (((h / 3) % 61) - 30).toFloat()
                withTransform({ rotate(tilt, centre) }) {
                    drawDoodle((row * 11 + col * 5 + h % 3) % DOODLE_KINDS, centre, radius, p.doodle, stroke)
                }
                // Small fillers in the gaps: beside this icon, and between this row and the next.
                drawFiller(
                    (h / 11) % 5,
                    Offset(x + (DOODLE_CELL_W / 2f + ((h / 5) % 21) - 10f) * s, y + (((h / 13) % 21) - 10f) * s),
                    s, p.doodle, stroke
                )
                drawFiller(
                    (h / 17) % 5,
                    Offset(x + (DOODLE_CELL_W / 4f + ((h / 19) % 17) - 8f) * s, y + (DOODLE_ROW_H / 2f + ((h / 23) % 17) - 8f) * s),
                    s, p.doodle, stroke
                )
                x += cellW
                col++
            }
            y += rowH
            row++
        }
    }
}

private const val DOODLE_KINDS = 28
private const val DOODLE_CELL_W = 116f
private const val DOODLE_ROW_H = 88f
private const val DOODLE_ICON_R = 42f
private const val DOODLE_STROKE = 3.0f

/** Path builder in icon units: (0,0) is the icon centre, 1.0 is the icon radius, y grows downwards. */
private class DoodlePath(private val cx: Float, private val cy: Float, private val r: Float) {
    val path = Path()
    fun mv(x: Float, y: Float) = path.moveTo(cx + x * r, cy + y * r)
    fun ln(x: Float, y: Float) = path.lineTo(cx + x * r, cy + y * r)
    fun cu(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
        path.cubicTo(cx + a * r, cy + b * r, cx + c * r, cy + d * r, cx + e * r, cy + f * r)
    fun qd(a: Float, b: Float, c: Float, d: Float) =
        path.quadraticBezierTo(cx + a * r, cy + b * r, cx + c * r, cy + d * r)
    fun arc(x: Float, y: Float, rad: Float, start: Float, sweep: Float, move: Boolean) =
        path.arcTo(
            androidx.compose.ui.geometry.Rect(cx + (x - rad) * r, cy + (y - rad) * r, cx + (x + rad) * r, cy + (y + rad) * r),
            start, sweep, move
        )
    fun close() = path.close()
}

private fun DrawScope.drawFiller(kind: Int, c: Offset, s: Float, color: Color, stroke: Stroke) {
    when (kind) {
        0 -> drawCircle(color, 9f * s, c, style = stroke)
        1 -> drawCircle(color, 4.2f * s, c)
        2 -> drawCircle(color, 13f * s, c, style = stroke)
        3 -> {
            val d = 10f * s
            val p = Path()
            p.moveTo(c.x, c.y - d)
            p.lineTo(c.x + d, c.y)
            p.lineTo(c.x, c.y + d)
            p.lineTo(c.x - d, c.y)
            p.close()
            drawPath(p, color, style = stroke)
        }
        else -> {
            val d = 9f * s
            drawLine(color, Offset(c.x - d, c.y), Offset(c.x + d, c.y), stroke.width, StrokeCap.Round)
            drawLine(color, Offset(c.x, c.y - d), Offset(c.x, c.y + d), stroke.width, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawDoodle(kind: Int, c: Offset, r: Float, color: Color, stroke: Stroke) {
    fun o(x: Float, y: Float) = Offset(c.x + x * r, c.y + y * r)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, o(x1, y1), o(x2, y2), stroke.width, StrokeCap.Round)
    fun ring(x: Float, y: Float, rad: Float) = drawCircle(color, rad * r, o(x, y), style = stroke)
    fun dot(x: Float, y: Float, rad: Float) = drawCircle(color, rad * r, o(x, y))
    fun box(x: Float, y: Float, w: Float, h: Float, corner: Float) =
        drawRoundRect(color, o(x, y), Size(w * r, h * r), CornerRadius(corner * r), style = stroke)
    fun shape(build: DoodlePath.() -> Unit) {
        val d = DoodlePath(c.x, c.y, r)
        d.build()
        drawPath(d.path, color, style = stroke)
    }
    when (kind) {
        0 -> { // smiley
            ring(0f, 0f, 0.95f)
            dot(-0.33f, -0.2f, 0.08f)
            dot(0.33f, -0.2f, 0.08f)
            shape { arc(0f, 0.05f, 0.55f, 25f, 130f, true) }
        }
        1 -> { // cup with steam
            shape {
                mv(-0.7f, -0.3f); ln(-0.55f, 0.75f); qd(-0.5f, 0.95f, -0.2f, 0.95f); ln(0.3f, 0.95f)
                qd(0.6f, 0.95f, 0.65f, 0.75f); ln(0.8f, -0.3f); close()
            }
            shape { mv(0.78f, -0.05f); cu(1.25f, -0.1f, 1.25f, 0.6f, 0.7f, 0.6f) }
            shape { mv(-0.25f, -0.55f); qd(-0.45f, -0.75f, -0.25f, -0.95f) }
            shape { mv(0.2f, -0.55f); qd(0f, -0.75f, 0.2f, -0.95f) }
        }
        2 -> { // apple
            shape {
                mv(0f, -0.45f); cu(-0.55f, -0.85f, -1f, -0.4f, -0.9f, 0.15f); cu(-0.8f, 0.75f, -0.35f, 1.05f, 0f, 0.85f)
                cu(0.35f, 1.05f, 0.8f, 0.75f, 0.9f, 0.15f); cu(1f, -0.4f, 0.55f, -0.85f, 0f, -0.45f)
            }
            line(0f, -0.45f, 0.1f, -0.85f)
            shape { mv(0.1f, -0.7f); qd(0.45f, -1f, 0.8f, -0.75f); qd(0.45f, -0.45f, 0.1f, -0.7f) }
        }
        3 -> { // camera
            box(-1f, -0.5f, 2f, 1.2f, 0.22f)
            ring(0f, 0.1f, 0.38f)
            shape { mv(-0.4f, -0.5f); ln(-0.25f, -0.8f); ln(0.25f, -0.8f); ln(0.4f, -0.5f) }
        }
        4 -> { // key
            ring(-0.6f, -0.35f, 0.38f)
            line(-0.3f, -0.1f, 0.95f, 0.85f)
            line(0.55f, 0.5f, 0.9f, 0.2f)
            line(0.8f, 0.7f, 1.1f, 0.45f)
        }
        5 -> { // light bulb
            shape { arc(0f, -0.25f, 0.65f, 130f, 280f, true) }
            shape { mv(-0.418f, 0.248f); ln(-0.3f, 0.65f); ln(0.3f, 0.65f); ln(0.418f, 0.248f) }
            line(-0.28f, 0.88f, 0.28f, 0.88f)
        }
        6 -> { // leaf
            shape { mv(-0.9f, 0.8f); cu(-1f, -0.4f, 0.2f, -1f, 0.95f, -0.9f); cu(1f, -0.1f, 0.3f, 0.9f, -0.9f, 0.8f) }
            line(-0.9f, 0.8f, 0.5f, -0.5f)
        }
        7 -> { // cloud
            shape {
                mv(-0.7f, 0.5f); cu(-1.2f, 0.5f, -1.2f, -0.3f, -0.6f, -0.3f); cu(-0.6f, -0.9f, 0.3f, -1f, 0.4f, -0.4f)
                cu(1.1f, -0.5f, 1.2f, 0.5f, 0.6f, 0.5f); close()
            }
        }
        8 -> { // star
            shape {
                for (i in 0 until 10) {
                    val a = (i * 36 - 90) * PI / 180.0
                    val rad = if (i % 2 == 0) 1f else 0.45f
                    val x = (cos(a) * rad).toFloat()
                    val y = (sin(a) * rad).toFloat()
                    if (i == 0) mv(x, y) else ln(x, y)
                }
                close()
            }
        }
        9 -> { // heart
            shape {
                mv(0f, 0.9f); cu(-1.6f, -0.2f, -0.7f, -1.2f, 0f, -0.4f); cu(0.7f, -1.2f, 1.6f, -0.2f, 0f, 0.9f)
            }
        }
        10 -> { // speech bubble
            box(-1f, -0.7f, 2f, 1.4f, 0.4f)
            shape { mv(-0.4f, 0.7f); ln(-0.7f, 1.15f); ln(0f, 0.7f) }
        }
        11 -> { // crescent
            val p = Path()
            p.addArc(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r), 60f, 240f)
            p.addArc(androidx.compose.ui.geometry.Rect(c.x - r * 0.45f, c.y - r * 0.85f, c.x + r * 1.15f, c.y + r * 0.75f), 290f, -220f)
            drawPath(p, color, style = stroke)
        }
        12 -> { // sparkle
            shape {
                mv(0f, -1f); qd(0f, 0f, 1f, 0f); qd(0f, 0f, 0f, 1f); qd(0f, 0f, -1f, 0f); qd(0f, 0f, 0f, -1f)
            }
        }
        13 -> { // flower
            for (i in 0 until 5) {
                val a = (i * 72 - 90) * PI / 180.0
                ring((cos(a) * 0.62).toFloat(), (sin(a) * 0.62).toFloat(), 0.38f)
            }
            ring(0f, 0f, 0.16f)
        }
        14 -> { // envelope
            box(-1f, -0.65f, 2f, 1.3f, 0.15f)
            shape { mv(-1f, -0.6f); ln(0f, 0.15f); ln(1f, -0.6f) }
        }
        15 -> { // umbrella
            shape { arc(0f, 0f, 0.95f, 180f, 180f, true) }
            shape { mv(-0.95f, 0f); qd(-0.63f, 0.3f, -0.32f, 0f); qd(0f, 0.3f, 0.32f, 0f); qd(0.63f, 0.3f, 0.95f, 0f) }
            shape { mv(0f, 0f); ln(0f, 0.8f); qd(0.02f, 1.05f, -0.32f, 0.98f) }
        }
        16 -> { // music note
            line(-0.15f, 0.6f, -0.15f, -0.8f)
            line(0.7f, 0.4f, 0.7f, -0.95f)
            line(-0.15f, -0.8f, 0.7f, -0.95f)
            ring(-0.45f, 0.65f, 0.3f)
            ring(0.4f, 0.45f, 0.3f)
        }
        17 -> { // ice cream
            ring(0f, -0.45f, 0.5f)
            shape { mv(-0.45f, 0.05f); ln(0f, 0.95f); ln(0.45f, 0.05f) }
            dot(0.05f, -1.05f, 0.09f)
        }
        18 -> { // gift
            box(-0.8f, -0.15f, 1.6f, 0.95f, 0.08f)
            box(-0.95f, -0.5f, 1.9f, 0.35f, 0.08f)
            line(0f, -0.5f, 0f, 0.8f)
            shape { mv(0f, -0.5f); cu(-0.6f, -1.1f, -0.8f, -0.5f, 0f, -0.5f) }
            shape { mv(0f, -0.5f); cu(0.6f, -1.1f, 0.8f, -0.5f, 0f, -0.5f) }
        }
        19 -> { // bag
            box(-0.8f, -0.3f, 1.6f, 1.3f, 0.15f)
            shape { mv(-0.4f, -0.3f); cu(-0.4f, -1f, 0.4f, -1f, 0.4f, -0.3f) }
        }
        20 -> { // paper plane
            shape { mv(-1f, -0.1f); ln(1f, -0.8f); ln(0.2f, 0.9f); ln(-0.1f, 0.2f); close() }
            line(-0.1f, 0.2f, 1f, -0.8f)
        }
        21 -> { // wheel
            ring(0f, 0f, 0.9f)
            ring(0f, 0f, 0.18f)
            for (i in 0 until 4) {
                val a = i * 45 * PI / 180.0
                val dx = (cos(a) * 0.9).toFloat()
                val dy = (sin(a) * 0.9).toFloat()
                line(-dx, -dy, dx, dy)
            }
        }
        22 -> { // phone
            box(-0.5f, -1f, 1f, 2f, 0.2f)
            line(-0.15f, 0.75f, 0.15f, 0.75f)
        }
        23 -> { // clock
            ring(0f, 0f, 0.95f)
            line(0f, 0f, 0f, -0.6f)
            line(0f, 0f, 0.45f, 0.2f)
        }
        24 -> { // lock
            box(-0.75f, -0.1f, 1.5f, 1.15f, 0.15f)
            shape { mv(-0.45f, -0.1f); ln(-0.45f, -0.45f); cu(-0.45f, -1.15f, 0.45f, -1.15f, 0.45f, -0.45f); ln(0.45f, -0.1f) }
            dot(0f, 0.4f, 0.1f)
        }
        25 -> { // pencil
            shape { mv(-1f, 0.9f); ln(-0.8f, 0.3f); ln(0.5f, -0.95f); ln(0.95f, -0.5f); ln(-0.35f, 0.8f); close() }
            line(-0.8f, 0.3f, -0.35f, 0.8f)
            line(0.3f, -0.75f, 0.75f, -0.3f)
        }
        26 -> { // fish
            shape { mv(-1f, 0f); cu(-0.5f, -0.7f, 0.3f, -0.7f, 0.65f, 0f); cu(0.3f, 0.7f, -0.5f, 0.7f, -1f, 0f) }
            shape { mv(0.65f, 0f); ln(1.05f, -0.45f); ln(1.05f, 0.45f); close() }
            dot(-0.6f, -0.1f, 0.07f)
        }
        else -> { // sun
            ring(0f, 0f, 0.45f)
            for (i in 0 until 8) {
                val a = i * 45 * PI / 180.0
                line((cos(a) * 0.7).toFloat(), (sin(a) * 0.7).toFloat(), (cos(a) * 1f).toFloat(), (sin(a) * 1f).toFloat())
            }
        }
    }
}
