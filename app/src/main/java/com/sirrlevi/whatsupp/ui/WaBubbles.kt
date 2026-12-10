package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Plain data for one message bubble, so the bubble UI can be drawn (and rendered in tests) without a database. */
internal data class WaQuote(
    val title: String,
    val fromMe: Boolean,
    val text: String,
    val kind: String = "TEXT",
    val thumbnailUri: String? = null
)

internal data class WaBubble(
    val id: String,
    val outgoing: Boolean,
    val text: String,
    val kind: String,
    val attachmentUri: String?,
    val time: String,
    val status: String,
    val edited: Boolean,
    val reactions: List<String>,
    val quote: WaQuote?,
    /** Only the first bubble of a run from the same sender carries the little tail. */
    val tail: Boolean,
    /** Vertical gap above this row in reference pixels (8.5 inside a run, 30 between runs). */
    val gapAbove: Float,
    /** Extra details of calls / voice notes, see `MessageEntity.extra`. */
    val extra: String = "",
    /** Contact photo for incoming voice notes. */
    val peerAvatarUri: String? = null,
    /** App user photo for outgoing voice notes. */
    val myAvatarUri: String? = null
)

// Geometry of the current WhatsApp chat design, measured on 1080 px wide screenshots (reference pixels).
internal const val BUBBLE_RADIUS = 52.5f
internal const val BUBBLE_MAX_WIDTH = 894f
internal const val BUBBLE_SIDE_MARGIN = 47f
/** A one-line bubble is never shorter than this; its content is centred in it. */
internal const val BUBBLE_MIN_HEIGHT = 103.3f
/** Incoming one-line bubbles measure a little taller than outgoing ones on the real screen. */
internal const val BUBBLE_MIN_HEIGHT_IN = 103.74f

/** Rounded bubble with the small tail used by the first message of a run. The tail is drawn outside the bounds. */
internal class WaBubbleShape(private val outgoing: Boolean, private val tail: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = density.density / REFERENCE_DENSITY
        val w = size.width
        val h = size.height
        val r = min(BUBBLE_RADIUS * s, min(w, h) / 2f)
        val path = Path()
        val tipOut = 19.2f * s
        val tipCurve = 16.2f * s
        val tipTop = 3.6f * s
        val tipBottom = 6.6f * s
        val joinY = if (outgoing) 28f * s else 29.5f * s
        if (tail && !outgoing) {
            path.moveTo(-tipCurve, 0f)
        } else {
            path.moveTo(r, 0f)
        }
        if (tail && outgoing) {
            path.lineTo(w + tipCurve, 0f)
            path.quadraticBezierTo(w + tipOut, 0f, w + tipOut, tipTop)
            path.lineTo(w + tipOut, tipBottom)
            path.lineTo(w, joinY)
        } else {
            path.lineTo(w - r, 0f)
            path.arcTo(Rect(w - 2 * r, 0f, w, 2 * r), -90f, 90f, false)
        }
        path.lineTo(w, h - r)
        path.arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
        path.lineTo(r, h)
        path.arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
        if (tail && !outgoing) {
            path.lineTo(0f, joinY)
            path.lineTo(-tipOut, tipBottom)
            path.lineTo(-tipOut, tipTop)
            path.quadraticBezierTo(-tipOut, 0f, -tipCurve, 0f)
        } else {
            path.lineTo(0f, r)
            path.arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private const val TICK_W = 45f
private const val TICK_H = 28f

/**
 * The delivery ticks: one check for sent, two for delivered, two blue ones for seen. The geometry was fitted to the
 * reference screenshot: round 4 px strokes, and the second check of the pair only keeps a short left stub.
 */
@Composable
internal fun WaTicks(status: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(TICK_W.px, TICK_H.px)) {
        val s = size.width / TICK_W
        val stroke = Stroke(width = 3.97f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun first(dx: Float): Path = Path().apply {
            moveTo((2.75f + dx) * s, 16.91f * s)
            lineTo((11.10f + dx) * s, 25.17f * s)
            lineTo((28.61f + dx) * s, 2.50f * s)
        }
        if (status == "SENT") {
            drawPath(first(13.55f), color, style = stroke)
        } else {
            drawPath(first(0f), color, style = stroke)
            val second = Path().apply {
                moveTo(21.93f * s, 22.50f * s)
                lineTo(24.66f * s, 25.22f * s)
                lineTo(42.14f * s, 2.61f * s)
            }
            drawPath(second, color, style = stroke)
        }
    }
}

/** Time (and ticks for outgoing messages) shown in the bottom-right corner of a bubble. */
@Composable
internal fun WaMeta(
    time: String,
    edited: Boolean,
    outgoing: Boolean,
    status: String,
    modifier: Modifier = Modifier,
    colorOverride: Color? = null
) {
    val p = LocalWaPalette.current
    val color = colorOverride ?: if (outgoing) p.metaOutgoing else p.metaIncoming
    val tickColor = if (status == "READ") p.tickRead else color
    val label = if (edited) "Edited $time" else time
    Layout(
        modifier = modifier,
        content = {
            BasicText(label, style = WaText.time.copy(color = color), maxLines = 1, softWrap = false)
            if (outgoing) WaTicks(status, tickColor)
        }
    ) { measurables, _ ->
        val s = density / REFERENCE_DENSITY
        val timeP = measurables[0].measure(Constraints())
        val tickP = measurables.getOrNull(1)?.measure(Constraints())
        val baseline = timeP[LastBaseline]
        val tickAbove = (25.5f * s).roundToInt()
        val tickBelow = (2.5f * s).roundToInt()
        val gap = (10f * s).roundToInt()
        val above = max(baseline, if (tickP != null) tickAbove else 0)
        val below = max(timeP.height - baseline, if (tickP != null) tickBelow else 0)
        val width = timeP.width + if (tickP != null) gap + tickP.width else 0
        layout(width, above + below, mapOf(LastBaseline to above)) {
            timeP.placeRelative(0, above - baseline)
            tickP?.placeRelative(timeP.width + gap, above - tickAbove)
        }
    }
}

// The quote block of the current design (reference pixels, measured on 1080 px wide screenshots).
internal const val QUOTE_RADIUS = 42f
internal const val QUOTE_MIN_HEIGHT = 132f
private const val QUOTE_BAR_W = 11.5f
internal const val QUOTE_INSET_L = 8.75f
internal const val QUOTE_INSET_T = 9f
internal const val QUOTE_INSET_R = 10f

/**
 * The grey block that shows the message being replied to, with a coloured bar on its left side. It is never shorter
 * than [QUOTE_MIN_HEIGHT]; when it has only one line of quoted text the lines sit in the middle of that height.
 */
@Composable
internal fun WaQuote(
    quote: WaQuote,
    outgoingBubble: Boolean,
    modifier: Modifier = Modifier,
    radius: Float = QUOTE_RADIUS
) {
    val p = LocalWaPalette.current
    val bg = if (outgoingBubble) p.quoteOutgoing else p.quoteIncoming
    val bar = if (quote.fromMe) p.green else p.purple
    val titleColor = if (quote.fromMe) p.titleMe else p.titleThem
    val bodyColor = if (outgoingBubble) p.quoteTextOutgoing else p.secondary
    val hasThumb = quote.kind in setOf("IMAGE", "GIF", "STICKER") && !quote.thumbnailUri.isNullOrBlank()
    Box(
        modifier
            .heightIn(min = QUOTE_MIN_HEIGHT.px)
            .clip(RoundedCornerShape(radius.px))
            .background(bg)
            .drawBehind { drawRect(bar, size = Size(QUOTE_BAR_W * density / REFERENCE_DENSITY, size.height)) },
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            Modifier.padding(
                start = 32.5f.px,
                top = 16.8f.px,
                end = if (hasThumb) (132 + 22).px else 22.px,
                bottom = 11.2f.px
            )
        ) {
            WaEmojiText(
                quote.title,
                style = WaText.quoteTitle.copy(color = titleColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(5.8f.px))
            val icon = when (quote.kind) {
                "IMAGE" -> Icons.Outlined.Image
                "VIDEO" -> Icons.Outlined.Videocam
                "GIF", "STICKER" -> Icons.Outlined.Image
                "AUDIO" -> Icons.Outlined.Mic
                "FILE" -> Icons.Outlined.Description
                else -> null
            }
            if (icon != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = bodyColor, modifier = Modifier.size(38.px))
                    Spacer(Modifier.width(8.px))
                    WaEmojiText(
                        quote.text,
                        style = WaText.quoteBody.copy(color = bodyColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                WaEmojiText(
                    quote.text,
                    style = WaText.quoteBody.copy(color = bodyColor),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (hasThumb) {
            AsyncImage(
                model = quote.thumbnailUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.CenterEnd).size(132.px)
            )
        }
    }
}

// Text bubble metrics of the current design, measured on 1080 px wide screenshots (reference pixels).
private const val TEXT_PAD_L_IN = 32f
private const val TEXT_PAD_L_OUT = 31.5f
private const val TEXT_PAD_R_IN = 33f
private const val TEXT_PAD_R_OUT = 32f
/** Space between the end of the last text line and the time. */
private const val META_GAP = 22f
/** Distance from the right edge of the bubble to the time (incoming) or to the ticks (outgoing). */
private const val META_INSET_IN = 32.55f
private const val META_INSET_OUT = 20.85f
/** Top of the bubble to the first text baseline (no quote), and from the bottom of the quote block to it. */
private const val TEXT_FIRST_BASELINE = 60.6f
private const val QUOTE_TO_FIRST_BASELINE = 61.8f
/** Last text baseline to the time baseline when the time shares the last line, and when it has a row of its own. */
private const val TIME_BELOW_TEXT_INLINE = 17f
private const val TIME_BELOW_TEXT_OWN_ROW = 55.3f
private const val BOTTOM_BELOW_TIME_INLINE = 18.2f
private const val BOTTOM_BELOW_TIME_OWN_ROW = 18.4f
/** Narrowest a reply bubble gets (the quote block never looks squeezed). */
private const val QUOTED_MIN_WIDTH_IN = 349.6f
private const val QUOTED_MIN_WIDTH_OUT = 362.6f
/** Big emoji on their own: top of the line box and the space under it. */
private const val EMOJI_TEXT_TOP = 28.3f
private const val EMOJI_BOTTOM_PAD = 25f
private const val EMOJI_TIME_ABOVE_BOTTOM = 18f
/**
 * Emoji inside a line of text (reference pixels): the box reserved for one, the size of the artwork, how much taller a
 * line that holds one gets, and a nudge down. Emoji on their own are sized from the font instead.
 */
private const val INLINE_EMOJI_BOX = 55f
private const val INLINE_EMOJI_IMAGE = 53.2f
private const val INLINE_EMOJI_LINE_EXTRA = 17.8f
private const val INLINE_EMOJI_DY = -0.26f
private const val INLINE_EMOJI_DX = -1.0f
private const val EMOJI_ONLY_BOX = 64f / 60f
private const val EMOJI_ONLY_IMAGE = 62.3f / 60f
private const val EMOJI_ONLY_DY = -0.6f / 60f
private const val EMOJI_ONLY_DX = -1.7f / 60f

// A photo, video, GIF or sticker inside a bubble (it also holds a quote or a caption), measured on the reference
// screenshots (reference pixels): the media is centred, 344 px wide in a bubble 355 px wide (5 px on the left, 6 on the
// right); with a quote the quote block starts 10.25 px below the top and the media 35.9 px below the quote block; the
// time is plain text 8.5 px above the bottom, 44.5 px under the media, and sits 5 px closer to the edge than in a text
// bubble.
private const val MEDIA_BUBBLE_SIDES = 11f
private const val MEDIA_PAD_TOP = 5f
private const val MEDIA_QUOTE_TOP = 10.25f
private const val MEDIA_QUOTE_TO_MEDIA = 35.9f
private const val MEDIA_TO_BOTTOM = 44.5f
private const val MEDIA_TIME_ABOVE_BOTTOM = 8.5f
private const val MEDIA_META_INSET_IN = 26.9f
private const val MEDIA_META_INSET_OUT = 15.85f
/** Bottom of a photo to the first baseline of its caption. */
private const val MEDIA_TO_FIRST_BASELINE = 57f

/**
 * Text bubble content: optional quote on top, message text, and the time/ticks tucked into the bottom-right corner.
 * When the last line of text has no room left for the time, the time moves to its own row, as in the reference.
 * Text and time are placed by their baselines, which is how the measured distances are defined.
 */
@Composable
internal fun WaTextBubbleBody(
    text: String,
    outgoing: Boolean,
    header: (@Composable (Modifier) -> Unit)?,
    meta: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    media: (@Composable (Modifier) -> Unit)? = null,
    textStyle: TextStyle = WaText.message,
    quoted: Boolean = false,
    emojiOnly: Boolean = false
) {
    val p = LocalWaPalette.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val style = textStyle.copy(color = p.text)
    val spans = rememberEmojiSpans(text)
    val bitmaps = rememberEmojiBitmaps(spans)
    val holder = remember { RichTextHolder() }
    Layout(
        modifier = modifier,
        content = {
            if (header != null) header(Modifier.layoutId("quote"))
            if (media != null) media(Modifier.layoutId("media"))
            if (text.isNotEmpty()) {
                // The text is measured and painted by layoutRichText / drawRichText (emoji artwork, wrapping, shrink-wrap).
                Spacer(
                    Modifier
                        .layoutId("text")
                        .semantics { contentDescription = text }
                        .drawBehind {
                            val layout = holder.layout
                            val metrics = holder.metrics
                            if (layout != null && metrics != null) drawRichText(layout, bitmaps.value, metrics)
                        }
                )
            }
            meta(Modifier.layoutId("meta"))
        }
    ) { measurables, constraints ->
        val s = density / REFERENCE_DENSITY
        fun r(v: Float) = (v * s).roundToInt()
        val quoteM = measurables.firstOrNull { it.layoutId == "quote" }
        val textM = measurables.firstOrNull { it.layoutId == "text" }
        val mediaM = measurables.firstOrNull { it.layoutId == "media" }
        val metaM = measurables.first { it.layoutId == "meta" }

        val padL = r(if (outgoing) TEXT_PAD_L_OUT else TEXT_PAD_L_IN)
        val padR = r(if (outgoing) TEXT_PAD_R_OUT else TEXT_PAD_R_IN)
        // Space around the header (quote block, or photo): the quote block has its own measured insets.
        val headL = if (quoted) r(QUOTE_INSET_L) else r(11f)
        val headR = if (quoted) r(QUOTE_INSET_R) else r(11f)
        val headT = if (quoted) r(if (mediaM != null) MEDIA_QUOTE_TOP else QUOTE_INSET_T) else r(11f)
        val inset = r(11f)
        val maxBubble = min(r(BUBBLE_MAX_WIDTH), constraints.maxWidth)
        val metaP = metaM.measure(Constraints())
        val metaInsetR = if (outgoing) r(META_INSET_OUT) else r(META_INSET_IN)
        val metaGap = r(META_GAP)
        val textMax = maxBubble - padL - padR

        run {
            var textW = 0
            var textH = 0
            var textFloatH = 0f
            var lastRight = 0
            var refAscent = 0f
            var refDescent = 0f
            var textP: Placeable? = null
            if (textM != null) {
                val fontPx = style.fontSize.toPx()
                val metrics = if (emojiOnly) {
                    EmojiMetrics(fontPx * EMOJI_ONLY_BOX, fontPx * EMOJI_ONLY_IMAGE, 0f, fontPx * EMOJI_ONLY_DY, fontPx * EMOJI_ONLY_DX)
                } else {
                    EmojiMetrics(INLINE_EMOJI_BOX * s, INLINE_EMOJI_IMAGE * s, INLINE_EMOJI_LINE_EXTRA * s, INLINE_EMOJI_DY * s, INLINE_EMOJI_DX * s)
                }
                val rich = layoutRichText(text, spans, measurer, style, textMax, metrics, this, layoutDirection)
                holder.layout = rich
                holder.metrics = metrics
                textW = rich.width
                textFloatH = rich.height
                textH = ceil(rich.height).toInt()
                lastRight = ceil(rich.lines.last().right).toInt()
                refAscent = rich.refAscent
                refDescent = rich.refDescent
                textP = textM.measure(Constraints.fixed(textW, textH))
            }

            val needForMeta = padL + lastRight + metaGap + metaP.width + metaInsetR
            val metaOnLastLine = textM == null || needForMeta <= maxBubble
            var w = if (textM == null) {
                padL + metaP.width + metaInsetR
            } else if (metaOnLastLine) {
                max(padL + textW + padR, needForMeta)
            } else {
                max(padL + textW + padR, padL + metaP.width + metaInsetR)
            }
            if (quoteM != null) {
                val natural = min(quoteM.maxIntrinsicWidth(Constraints.Infinity), maxBubble - headL - headR) + headL + headR
                w = max(w, natural)
                if (quoted) w = max(w, r(if (outgoing) QUOTED_MIN_WIDTH_OUT else QUOTED_MIN_WIDTH_IN))
            }
            val mediaP = mediaM?.measure(Constraints())
            if (mediaP != null) w = max(w, mediaP.width + r(MEDIA_BUBBLE_SIDES))
            w = min(w, maxBubble)
            val quoteP = quoteM?.measure(Constraints.fixedWidth(w - headL - headR))
            val metaBaseline = metaP[LastBaseline]
            // The photo or sticker is centred; it starts below the quote block, or near the top without one.
            val mediaX = if (mediaP != null) (w - mediaP.width) / 2 else 0
            val mediaY = when {
                mediaP == null -> 0
                quoteP != null -> headT + quoteP.height + r(MEDIA_QUOTE_TO_MEDIA)
                else -> r(MEDIA_PAD_TOP)
            }
            val mediaBottom = if (mediaP != null) mediaY + mediaP.height else 0

            if (textM == null && mediaP != null) {
                // Photo or sticker (with a quote above it): the time is plain text near the bottom corner.
                val h = mediaBottom + r(MEDIA_TO_BOTTOM)
                val metaY = h - r(MEDIA_TIME_ABOVE_BOTTOM) - metaBaseline
                val metaR = r(if (outgoing) MEDIA_META_INSET_OUT else MEDIA_META_INSET_IN)
                layout(w, h) {
                    quoteP?.placeRelative(headL, headT)
                    mediaP.placeRelative(mediaX, mediaY)
                    metaP.placeRelative(w - metaR - metaP.width, metaY)
                }
            } else if (textM == null) {
                // Header (file) with the time on a row of its own underneath.
                val textY = headT + (quoteP?.height ?: 0) + r(11.7f)
                val h = textY + r(25.3f)
                val metaY = h - r(19.5f) - metaBaseline
                layout(w, h) {
                    quoteP?.placeRelative(headL, headT)
                    metaP.placeRelative(w - metaInsetR - metaP.width, metaY)
                }
            } else {
                var textY: Float
                var timeBase: Float
                var hF: Float
                if (emojiOnly) {
                    textY = EMOJI_TEXT_TOP * s
                    hF = textY + textFloatH + EMOJI_BOTTOM_PAD * s
                    timeBase = hF - EMOJI_TIME_ABOVE_BOTTOM * s
                } else {
                    // The distances were measured from baselines of plain lines. Anchoring the top of the text box
                    // to the first baseline and its bottom to the time lets a line that holds an emoji, which is
                    // taller, push the baseline down and the time further away, as WhatsApp does.
                    val firstBaseAbs = when {
                        mediaP != null -> mediaBottom + MEDIA_TO_FIRST_BASELINE * s
                        quoteP != null -> headT + quoteP.height + QUOTE_TO_FIRST_BASELINE * s
                        else -> TEXT_FIRST_BASELINE * s
                    }
                    textY = firstBaseAbs - refAscent
                    val lastBaseAbs = textY + textFloatH - refDescent
                    if (metaOnLastLine) {
                        timeBase = lastBaseAbs + TIME_BELOW_TEXT_INLINE * s
                        hF = timeBase + BOTTOM_BELOW_TIME_INLINE * s
                    } else {
                        timeBase = lastBaseAbs + TIME_BELOW_TEXT_OWN_ROW * s
                        hF = timeBase + BOTTOM_BELOW_TIME_OWN_ROW * s
                    }
                    // A one-line bubble is never shorter than the minimum; the text sits a little above the middle.
                    val minH = (if (outgoing) BUBBLE_MIN_HEIGHT else BUBBLE_MIN_HEIGHT_IN) * s
                    if (hF < minH) {
                        val shift = (minH - hF) * 0.4f
                        textY += shift
                        timeBase += shift
                        hF = minH
                    }
                }
                val h = hF.roundToInt()
                val metaY = (timeBase - metaBaseline).roundToInt()
                layout(w, h) {
                    quoteP?.placeRelative(headL, headT)
                    mediaP?.placeRelative(mediaX, mediaY)
                    textP?.placeRelative(padL, textY.roundToInt())
                    metaP.placeRelative(w - metaInsetR - metaP.width, metaY)
                }
            }
        }
    }
}

/** Dark pill used for the time under big emoji and for date labels. */
@Composable
internal fun WaPill(
    label: String,
    modifier: Modifier = Modifier,
    tickStatus: String? = null,
    background: Color? = null,
    textColor: Color? = null,
    verticalPadding: Float = 20f
) {
    val p = LocalWaPalette.current
    val ink = textColor ?: p.metaIncoming
    Row(
        modifier
            .clip(RoundedCornerShape(36.px))
            .background(background ?: p.pill)
            .padding(horizontal = 22.px, vertical = verticalPadding.px),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(label, style = WaText.time.copy(color = ink), maxLines = 1, softWrap = false)
        if (tickStatus != null) {
            Spacer(Modifier.width(12.px))
            WaTicks(tickStatus, if (tickStatus == "READ") p.tickRead else ink)
        }
    }
}

/** Round quick-forward button that sits beside photos, videos, GIFs and stickers (looks only, nothing is forwarded). */
@Composable
internal fun WaForwardButton(modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    val ink = if (p.forwardCircle.alpha < 1f) Color(0xFF3B4A54) else Color.White
    Canvas(modifier.size(87.px).background(p.forwardCircle, CircleShape)) {
        val u = size.width / 350f
        val c = Offset(size.width / 2f, size.height / 2f)
        fun pt(x: Float, y: Float) = Offset(c.x + x * u, c.y + y * u)
        val path = Path().apply {
            val a = pt(-98f, 68f); moveTo(a.x, a.y)
            val b = pt(-98f, 28f); lineTo(b.x, b.y)
            val q = pt(-98f, -12f); val e = pt(-58f, -12f); quadraticBezierTo(q.x, q.y, e.x, e.y)
            val f = pt(40f, -12f); lineTo(f.x, f.y)
            for (tipX in floatArrayOf(42f, 97f)) {
                val t1 = pt(tipX - 62f, -64f); val t = pt(tipX, -12f); val t2 = pt(tipX - 62f, 40f)
                moveTo(t1.x, t1.y); lineTo(t.x, t.y); lineTo(t2.x, t2.y)
            }
        }
        drawPath(path, ink, style = Stroke(width = 21f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** "This message was deleted" / "You deleted this message" as WhatsApp shows them: stop icon, italic text. */
internal fun isDeletedPlaceholder(text: String): Boolean =
    text == "This message was deleted" || text == "You deleted this message"

@Composable
private fun WaDeletedBody(m: WaBubble) {
    val p = LocalWaPalette.current
    val ink = if (m.outgoing) p.metaOutgoing else p.metaIncoming
    Row(Modifier.height(94.px).padding(start = 26.px, end = 25.px)) {
        Canvas(Modifier.align(Alignment.CenterVertically).size(55.px)) {
            val w = 5f * size.width / 55f
            val r = size.width / 2f - w / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(ink, radius = r, center = c, style = Stroke(width = w))
            val d = r * 0.7071f
            drawLine(ink, Offset(c.x - d, c.y - d), Offset(c.x + d, c.y + d), strokeWidth = w, cap = StrokeCap.Round)
        }
        Spacer(Modifier.width(19.px))
        BasicText(
            m.text,
            Modifier.align(Alignment.CenterVertically),
            style = WaText.message.copy(color = ink, fontStyle = FontStyle.Italic),
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(51.px))
        WaMeta(m.time, m.edited, m.outgoing, m.status, Modifier.align(Alignment.Bottom).padding(bottom = 11.px))
    }
}

// Reaction badge of the current design, measured on the reference screenshots (reference pixels): 73 px high, a ring in
// the top bar colour (3 px at the sides and on top, 4 px below) around a 71 x 66 px badge, and the emoji painted at
// 41 px, a little left of and below the middle of the badge.
private const val CHIP_H = 73f
private const val CHIP_RING_SIDE = 3f
private const val CHIP_RING_TOP = 3f
private const val CHIP_RING_BOTTOM = 4f
/** Room for one emoji, and the size its picture is painted at inside that room. */
private const val CHIP_EMOJI = 43f
private const val CHIP_EMOJI_IMAGE = 41f
private const val CHIP_EMOJI_DX = -1.05f
private const val CHIP_EMOJI_DY = 1.45f
private const val CHIP_PAD_X = 14f
/** How far the badge hangs below the bubble, and the room kept free under a reacted row. */
private const val CHIP_BELOW_BUBBLE = 61.85f
private const val CHIP_ROW_SPACE = 60.3f
/** The badge sits 1.4 px in from the bubble edge, measured to the edge of its fill, so the (thinner) ring adds 1 px. */
private const val CHIP_EDGE_INSET = 2.4f

/** Round emoji badge that overlaps the bottom edge of a bubble. */
@Composable
internal fun WaReactionChip(reactions: List<String>, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    val ring = if (p.dark) p.topBar else p.wallpaper
    val fill = p.incoming
    val shown = reactions.take(3)
    val fillW = shown.size * CHIP_EMOJI + 2 * CHIP_PAD_X
    val fillH = CHIP_H - CHIP_RING_TOP - CHIP_RING_BOTTOM
    Row(
        modifier
            .width((fillW + 2 * CHIP_RING_SIDE).px)
            .height(CHIP_H.px)
            .drawBehind {
                // Drawn with exact (fractional) sizes: layout padding would round the ring to whole pixels.
                val s = density / REFERENCE_DENSITY
                drawRoundRect(ring, size = size, cornerRadius = CornerRadius(size.height / 2f))
                drawRoundRect(
                    fill,
                    topLeft = Offset(CHIP_RING_SIDE * s, CHIP_RING_TOP * s),
                    size = Size(fillW * s, fillH * s),
                    cornerRadius = CornerRadius(fillH * s / 2f)
                )
            }
            .padding(start = (CHIP_RING_SIDE + CHIP_PAD_X).px, top = CHIP_RING_TOP.px, bottom = CHIP_RING_BOTTOM.px),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        shown.forEach { emoji -> WaChipEmoji(emoji, Modifier.size(width = CHIP_EMOJI.px, height = fillH.px)) }
    }
}

/** One emoji of the badge: its WhatsApp artwork painted at an exact size and position (no text layout involved). */
@Composable
private fun WaChipEmoji(emoji: String, modifier: Modifier = Modifier) {
    val spans = rememberEmojiSpans(emoji)
    val bitmaps by rememberEmojiBitmaps(spans)
    if (spans.isEmpty()) {
        // No artwork packaged (or not read yet): the system emoji.
        Box(modifier, contentAlignment = Alignment.Center) { WaEmojiText(emoji, style = WaText.reaction, emojiScale = 1.0f) }
        return
    }
    val image = bitmaps[spans.first().asset]
    Canvas(modifier) {
        if (image == null) return@Canvas
        val s = density / REFERENCE_DENSITY
        val side = CHIP_EMOJI_IMAGE * s
        val left = size.width / 2f - side / 2f + CHIP_EMOJI_DX * s
        val top = size.height / 2f - side / 2f + CHIP_EMOJI_DY * s
        withTransform({
            translate(left, top)
            scale(side / image.width, side / image.height, pivot = Offset.Zero)
        }) {
            drawImage(image, filterQuality = FilterQuality.High)
        }
    }
}

// One emoji on its own: no bubble, the artwork sits on the wallpaper and the time is in a rounded pill under it.
// Measured on the fifth reference screenshot (reference pixels): the artwork is 123.75 px (45 dp) square, centred
// 61.11 px in from the outer edge of the row; the pill is 74.4 px high with 33.6 px corners and ends 4.31 px short of
// that edge; the time is 22.55 px from the pill's inner end, the ticks follow after 9.2 px and end 20.5 px from the
// outer end. Positions are in px from the top of the row, and the row is 241 px high.
private const val LONE_W = 207f
private const val LONE_ROW_H = 241f
private const val LONE_ART = 123.75f
private const val LONE_ART_CX = 61.11f
private const val LONE_ART_TOP = 24.67f
private const val LONE_PILL_EDGE = 4.31f
private const val LONE_PILL_TOP = 166.55f
private const val LONE_PILL_H = 74.4f
private const val LONE_PILL_RADIUS = 33.6f
private const val LONE_PAD_INNER = 22.55f
private const val LONE_PAD_OUTER = 20.5f
private const val LONE_TICK_GAP = 9.2f
private const val LONE_BASELINE = 215.96f
private const val LONE_TICK_ABOVE = 24f

/** Fractional positions worked out while measuring the row, read when it is drawn (px of the row). */
private class LoneEmojiGeometry {
    var artLeft = 0f
    var artTop = 0f
    var artSide = 0f
    var pillLeft = 0f
    var pillTop = 0f
    var pillRight = 0f
    var pillBottom = 0f
    var pillRadius = 0f
}

/** True for a message that is one emoji and nothing else: it is shown without a bubble. */
internal fun isLoneEmoji(kind: String, hasQuote: Boolean, text: String): Boolean {
    val plain = kind != "IMAGE" && kind != "VIDEO" && kind != "FILE" && kind != "GIF" && kind != "STICKER" &&
        kind != "CALL" && kind != "AUDIO"
    return plain && !hasQuote && isEmojiOnly(text) && emojiCount(text) == 1
}

/**
 * The lone emoji row. Its WhatsApp artwork and the pill are painted with exact (fractional) sizes and positions, the
 * time and the ticks are laid out as text on top of the pill.
 */
@Composable
private fun WaLoneEmoji(m: WaBubble, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    val outgoing = m.outgoing
    val fill = if (outgoing) p.outgoing else p.incoming
    val ink = if (outgoing) p.metaOutgoing else p.metaIncoming
    val emoji = m.text.trim()
    val spans = rememberEmojiSpans(emoji)
    val bitmaps by rememberEmojiBitmaps(spans)
    val image = spans.firstOrNull()?.let { bitmaps[it.asset] }
    val holder = remember { LoneEmojiGeometry() }
    Layout(
        modifier = modifier
            .semantics { contentDescription = emoji }
            .drawBehind {
                if (image != null) {
                    withTransform({
                        translate(holder.artLeft, holder.artTop)
                        scale(holder.artSide / image.width, holder.artSide / image.height, pivot = Offset.Zero)
                    }) {
                        drawImage(image, filterQuality = FilterQuality.High)
                    }
                }
                drawRoundRect(
                    fill,
                    topLeft = Offset(holder.pillLeft, holder.pillTop),
                    size = Size(holder.pillRight - holder.pillLeft, holder.pillBottom - holder.pillTop),
                    cornerRadius = CornerRadius(holder.pillRadius)
                )
            },
        content = {
            if (spans.isEmpty()) {
                // No artwork packaged (or not read yet): the system emoji.
                Box(Modifier.layoutId("fallback"), contentAlignment = Alignment.Center) {
                    WaEmojiText(emoji, style = WaText.emojiOne.copy(color = p.text), emojiScale = 1.0f)
                }
            }
            BasicText(m.time, Modifier.layoutId("time"), style = WaText.time.copy(color = ink), maxLines = 1, softWrap = false)
            if (outgoing) WaTicks(m.status, if (m.status == "READ") p.tickRead else ink, Modifier.layoutId("ticks"))
        }
    ) { measurables, _ ->
        val s = density / REFERENCE_DENSITY
        fun r(v: Float) = (v * s).roundToInt()
        val timeP = measurables.first { it.layoutId == "time" }.measure(Constraints())
        val tickP = measurables.firstOrNull { it.layoutId == "ticks" }?.measure(Constraints())
        val width = r(LONE_W)
        val height = r(LONE_ROW_H)
        val artSide = LONE_ART * s
        val artSideInt = artSide.roundToInt()
        val fallbackP = measurables.firstOrNull { it.layoutId == "fallback" }
            ?.measure(Constraints.fixed(artSideInt, artSideInt))

        // The artwork and the pill lean towards the outer edge of the row: the right edge for my messages.
        val artLeft = if (outgoing) width - (LONE_ART_CX * s) - artSide / 2f else LONE_ART_CX * s - artSide / 2f
        val contentW = timeP.width + (if (tickP != null) LONE_TICK_GAP * s + tickP.width else 0f)
        val pillW = LONE_PAD_INNER * s + contentW + (if (tickP != null) LONE_PAD_OUTER else LONE_PAD_INNER) * s
        val pillLeft = if (outgoing) width - LONE_PILL_EDGE * s - pillW else LONE_PILL_EDGE * s
        holder.artLeft = artLeft
        holder.artTop = LONE_ART_TOP * s
        holder.artSide = artSide
        holder.pillLeft = pillLeft
        holder.pillTop = LONE_PILL_TOP * s
        holder.pillRight = pillLeft + pillW
        holder.pillBottom = (LONE_PILL_TOP + LONE_PILL_H) * s
        holder.pillRadius = LONE_PILL_RADIUS * s

        val baselineY = r(LONE_BASELINE)
        val timeX = (pillLeft + LONE_PAD_INNER * s).roundToInt()
        layout(width, height) {
            fallbackP?.place(artLeft.roundToInt(), (LONE_ART_TOP * s).roundToInt())
            timeP.place(timeX, baselineY - timeP[LastBaseline])
            tickP?.place(timeX + timeP.width + (LONE_TICK_GAP * s).roundToInt(), baselineY - r(LONE_TICK_ABOVE))
        }
    }
}

internal fun emojiStyle(text: String): TextStyle {
    var n = 0
    var i = 0
    val t = text.trim()
    while (i < t.length) {
        val cp = t.codePointAt(i)
        i += Character.charCount(cp)
        if (cp == 0x200D || cp == 0xFE0F || cp in 0x1F3FB..0x1F3FF || Character.isWhitespace(cp)) continue
        n++
    }
    return when { n <= 1 -> WaText.emojiOne; n == 2 -> WaText.emojiTwo; else -> WaText.emojiThree }
}

/** Number of visible emoji in an emoji-only message (joiners, variation selectors and skin tones do not count). */
internal fun emojiCount(text: String): Int {
    var n = 0
    var i = 0
    val t = text.trim()
    while (i < t.length) {
        val cp = t.codePointAt(i)
        i += Character.charCount(cp)
        if (cp == 0x200D || cp == 0xFE0F || cp in 0x1F3FB..0x1F3FF || Character.isWhitespace(cp)) continue
        n++
    }
    return n
}

internal fun isEmojiOnly(text: String): Boolean {
    val t = text.trim()
    if (t.isEmpty() || t.length > 24) return false
    var visible = 0
    var i = 0
    while (i < t.length) {
        val cp = t.codePointAt(i)
        i += Character.charCount(cp)
        if (cp == 0x200D || cp == 0xFE0F || cp in 0x1F3FB..0x1F3FF || Character.isWhitespace(cp)) continue
        val emojiLike = cp >= 0x1F000 || cp in 0x2190..0x2BFF || cp == 0x00A9 || cp == 0x00AE || cp == 0x203C || cp == 0x2049
        if (!emojiLike) return false
        visible++
    }
    return visible in 1..3
}

/** Width / height of media already seen, so a row has its final height the next time it scrolls into view. */
private val mediaRatios = java.util.concurrent.ConcurrentHashMap<String, Float>()

/** Cheap first guess of a photo's shape from its file header (no pixels are decoded). */
private fun boundsRatio(context: android.content.Context, uri: String?, kind: String): Float? {
    if (uri.isNullOrBlank() || kind == "VIDEO") return null
    return runCatching {
        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth > 0 && options.outHeight > 0) options.outWidth.toFloat() / options.outHeight else null
    }.getOrNull()?.also { mediaRatios[uri] = it }
}

private val videoFrames = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

/** First frame of a video (null until it is read), used as the thumbnail in the bubble. */
@Composable
private fun rememberVideoFrame(uri: String?): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    var frame by remember(uri) { mutableStateOf(uri?.let { videoFrames[it] }) }
    LaunchedEffect(uri) {
        if (uri.isNullOrBlank() || frame != null) return@LaunchedEffect
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, android.net.Uri.parse(uri))
                    retriever.getFrameAtTime(0)?.asImageBitmap()
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
        if (found != null) {
            videoFrames[uri] = found
            frame = found
        }
    }
    return frame
}

// Photo, video, GIF and sticker boxes: square corners, 344 px on a side for a square picture (measured on the reference
// screenshots; a sticker's artwork sits inside its 344 px box with a margin of its own). Other shapes keep the area of
// that square, so a 4:3 picture is about 397 x 298.
private const val MEDIA_SIDE = 344f

/** Width and height (reference pixels) of a photo with the given width / height ratio. */
internal fun mediaBoxSize(ratio: Float): Pair<Float, Float> {
    val r = if (ratio.isFinite() && ratio > 0f) ratio.coerceIn(0.5f, 2f) else 1f
    val root = sqrt(r)
    return Pair(MEDIA_SIDE * root, MEDIA_SIDE / root)
}

/** Photo / video / sticker / file block: shown at the top of a bubble, or on the wallpaper with its time pill. */
@Composable
private fun WaMediaHeader(m: WaBubble) {
    val p = LocalWaPalette.current
    val context = LocalContext.current.applicationContext
    when (m.kind) {
        "IMAGE", "VIDEO", "GIF" -> {
            val stored = m.extra.substringBefore('|').toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }
            val frame = if (m.kind == "VIDEO") rememberVideoFrame(m.attachmentUri) else null
            val known = remember(m.attachmentUri) { m.attachmentUri?.let { mediaRatios[it] } }
            var ratio by remember(m.attachmentUri, m.extra) {
                mutableStateOf(stored ?: known ?: boundsRatio(context, m.attachmentUri, m.kind) ?: 1f)
            }
            if (frame != null) ratio = frame.width.toFloat() / frame.height
            val (boxW, boxH) = mediaBoxSize(ratio)
            Box(
                Modifier
                    .width(boxW.px)
                    .height(boxH.px)
                    .background(p.quoteIncoming)
            ) {
                if (frame != null) {
                    Image(frame, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                } else if (!m.attachmentUri.isNullOrBlank()) {
                    AsyncImage(
                        model = m.attachmentUri,
                        imageLoader = WaAnimatedImageLoader.get(context),
                        contentDescription = null,
                        contentScale = if (m.kind == "GIF") ContentScale.Fit else ContentScale.Crop,
                        onSuccess = { ok ->
                            val d = ok.result.drawable
                            if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0 && stored == null) {
                                val r = d.intrinsicWidth.toFloat() / d.intrinsicHeight
                                m.attachmentUri?.let { mediaRatios[it] = r }
                                ratio = r
                            }
                        },
                        modifier = Modifier.matchParentSize()
                    )
                }
                if (m.kind == "VIDEO") {
                    Box(
                        Modifier.align(Alignment.Center).size(150.px).background(Color(0x99000000), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(96.px))
                    }
                }
            }
        }
        "STICKER" -> Box(
            Modifier.size(MEDIA_SIDE.px),
            contentAlignment = Alignment.Center
        ) {
            if (!m.attachmentUri.isNullOrBlank()) {
                AsyncImage(
                    model = m.attachmentUri,
                    imageLoader = WaAnimatedImageLoader.get(context),
                    contentDescription = "Sticker",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        else -> Row(
            Modifier
                .width(676.px)
                .clip(RoundedCornerShape(16.5.px))
                .background(if (m.outgoing) p.quoteOutgoing else p.quoteIncoming)
                .padding(horizontal = 30.px, vertical = 28.px),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Description, contentDescription = null, tint = p.secondary, modifier = Modifier.size(72.px))
            Spacer(Modifier.width(24.px))
            WaEmojiText(
                if (m.text.isBlank()) "Document" else m.text,
                style = WaText.message.copy(color = p.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// A photo, video, GIF or sticker on its own (no caption, no quote) has no bubble. Measured on the reference screenshots
// (reference pixels): an invisible block 5 px wider than the picture on each side and 5 px above it; the time pill (the
// same one as under a lone emoji) hangs 3.2 px over the bottom of the picture, 4.4 px short of the block's right edge
// whichever side the message is on, and ends the block. A 87 px forward button sits 24 px away on the open side, 2 px
// above the middle of the block.
private const val FLOAT_PAD = 5f
private const val FLOAT_PILL_OVERLAP = 3.2f
private const val FLOAT_PILL_EDGE = 4.4f
/** Padding of the pill's text: the pill with ticks (my messages) is a little tighter than the one under a lone emoji. */
private const val FLOAT_PAD_INNER_OUT = 21.4f
private const val FLOAT_PAD_OUTER_OUT = 19.35f
internal const val FORWARD_GAP = 24f
internal const val FORWARD_DY = -2f

/** Fractional pill position worked out while measuring the block, read when it is drawn (px of the block). */
private class FloatingMediaGeometry {
    var pillLeft = 0f
    var pillTop = 0f
    var pillRight = 0f
    var pillBottom = 0f
    var pillRadius = 0f
}

/** True for a photo, video, GIF or sticker that stands on the wallpaper: no caption and no quote. */
internal fun isFloatingMedia(kind: String, hasQuote: Boolean, text: String): Boolean {
    if (hasQuote) return false
    return kind == "STICKER" || ((kind == "IMAGE" || kind == "VIDEO" || kind == "GIF") && text.isBlank())
}

@Composable
private fun WaFloatingMedia(m: WaBubble, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    val outgoing = m.outgoing
    val fill = if (outgoing) p.outgoing else p.incoming
    val ink = if (outgoing) p.metaOutgoing else p.metaIncoming
    val holder = remember { FloatingMediaGeometry() }
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.layoutId("media")) { WaMediaHeader(m) }
            // The pill is a layer of its own so it paints over the bottom edge of the picture and under the time.
            Spacer(
                Modifier.layoutId("pill").drawBehind {
                    drawRoundRect(
                        fill,
                        topLeft = Offset(holder.pillLeft, holder.pillTop),
                        size = Size(holder.pillRight - holder.pillLeft, holder.pillBottom - holder.pillTop),
                        cornerRadius = CornerRadius(holder.pillRadius)
                    )
                }
            )
            BasicText(m.time, Modifier.layoutId("time"), style = WaText.time.copy(color = ink), maxLines = 1, softWrap = false)
            if (outgoing) WaTicks(m.status, if (m.status == "READ") p.tickRead else ink, Modifier.layoutId("ticks"))
        }
    ) { measurables, _ ->
        val s = density / REFERENCE_DENSITY
        fun r(v: Float) = (v * s).roundToInt()
        val mediaP = measurables.first { it.layoutId == "media" }.measure(Constraints())
        val timeP = measurables.first { it.layoutId == "time" }.measure(Constraints())
        val tickP = measurables.firstOrNull { it.layoutId == "ticks" }?.measure(Constraints())
        val pad = r(FLOAT_PAD)
        val width = mediaP.width + 2 * pad
        val pillTop = pad + mediaP.height - FLOAT_PILL_OVERLAP * s
        val height = (pillTop + LONE_PILL_H * s).roundToInt()
        val pillLayer = measurables.first { it.layoutId == "pill" }.measure(Constraints.fixed(width, height))

        val contentW = timeP.width + (if (tickP != null) LONE_TICK_GAP * s + tickP.width else 0f)
        val padInner = if (tickP != null) FLOAT_PAD_INNER_OUT else LONE_PAD_INNER
        val padOuter = if (tickP != null) FLOAT_PAD_OUTER_OUT else LONE_PAD_INNER
        val pillW = (padInner + padOuter) * s + contentW
        val pillRight = width - FLOAT_PILL_EDGE * s
        val pillLeft = pillRight - pillW
        holder.pillLeft = pillLeft
        holder.pillTop = pillTop
        holder.pillRight = pillRight
        holder.pillBottom = pillTop + LONE_PILL_H * s
        holder.pillRadius = LONE_PILL_RADIUS * s

        val baselineY = (pillTop + (LONE_BASELINE - LONE_PILL_TOP) * s).roundToInt()
        val timeX = (pillLeft + padInner * s).roundToInt()
        layout(width, height) {
            mediaP.place(pad, pad)
            pillLayer.place(0, 0)
            timeP.place(timeX, baselineY - timeP[LastBaseline])
            tickP?.place(timeX + timeP.width + (LONE_TICK_GAP * s).roundToInt(), baselineY - r(LONE_TICK_ABOVE))
        }
    }
}

/** Round hint that slides in behind a bubble while it is dragged to the right (swipe to reply). */
@Composable
private fun WaSwipeHint(progress: Float, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Box(
        modifier
            .padding(start = 30.px)
            .size(78.px)
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                val scale = 0.6f + 0.4f * progress.coerceIn(0f, 1f)
                scaleX = scale
                scaleY = scale
            }
            .background(p.pill, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = p.secondary, modifier = Modifier.size(44.px))
    }
}

/** One chat row: the bubble (or big emoji), its optional reaction badge, and the correct side margin and gap. */
@Composable
internal fun WaMessageRow(
    m: WaBubble,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onSwipeReply: (() -> Unit)? = null
) {
    val p = LocalWaPalette.current
    val isCall = m.kind == "CALL"
    val isVoice = m.kind == "AUDIO"
    val hasMedia = m.kind in setOf("IMAGE", "VIDEO", "FILE", "GIF", "STICKER")
    // Photos, videos, GIFs and stickers with no caption and no quote stand on the wallpaper without a bubble.
    val floatingMedia = isFloatingMedia(m.kind, m.quote != null, m.text)
    val pictureInBubble = hasMedia && m.kind != "FILE"
    val emojiOnly = !hasMedia && !isCall && !isVoice && m.quote == null && isEmojiOnly(m.text)
    // One emoji on its own sits on the wallpaper with no bubble, only the time pill; two or three go in a bubble.
    val singleEmoji = isLoneEmoji(m.kind, m.quote != null, m.text)

    // Swipe to reply: the bubble follows the finger to the right, a reply hint appears, and letting go past the
    // threshold starts a reply to this message.
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val s = LocalDensity.current.density / REFERENCE_DENSITY
    val maxDrag = 190f * s
    val threshold = 120f * s
    val swipe = if (onSwipeReply != null) Modifier.pointerInput(onSwipeReply) {
        detectHorizontalDragGestures(
            onDragEnd = {
                val reached = drag.value >= threshold
                scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f)) }
                if (reached) onSwipeReply()
            },
            onDragCancel = { scope.launch { drag.animateTo(0f) } },
            onHorizontalDrag = { change, delta ->
                change.consume()
                val next = (drag.value + delta * 0.7f).coerceIn(0f, maxDrag)
                scope.launch { drag.snapTo(next) }
            }
        )
    } else Modifier

    Box(
        modifier
            .fillMaxWidth()
            .background(if (selected) p.green.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(18.px))
            .padding(top = m.gapAbove.px)
            .then(swipe)
    ) {
        if (onSwipeReply != null && drag.value > 0f) {
            WaSwipeHint(drag.value / threshold, Modifier.align(Alignment.CenterStart))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(drag.value.roundToInt(), 0) }
                .padding(
                    start = if (m.outgoing) 0.px else BUBBLE_SIDE_MARGIN.px,
                    end = if (m.outgoing) BUBBLE_SIDE_MARGIN.px else 0.px
                ),
            contentAlignment = if (m.outgoing) Alignment.TopEnd else Alignment.TopStart
        ) {
            Column(horizontalAlignment = if (m.outgoing) Alignment.End else Alignment.Start) {
                val forwardable = m.kind == "IMAGE" || m.kind == "VIDEO" || m.kind == "GIF" || m.kind == "STICKER"
                Row(verticalAlignment = Alignment.CenterVertically) {
                if (forwardable && m.outgoing) {
                    WaForwardButton(Modifier.offset(y = FORWARD_DY.px))
                    Spacer(Modifier.width(FORWARD_GAP.px))
                }
                Box(
                    if (onLongClick != null || onClick != null) Modifier.pointerInput(onClick, onLongClick) {
                        detectTapGestures(
                            onTap = { onClick?.invoke() },
                            onLongPress = { onLongClick?.invoke() }
                        )
                    } else Modifier
                ) {
                    if (floatingMedia) {
                        WaFloatingMedia(m)
                    } else if (singleEmoji) {
                        WaLoneEmoji(m)
                    } else {
                        val header: (@Composable (Modifier) -> Unit)? = if (m.quote != null || (hasMedia && !pictureInBubble)) {
                            { mod: Modifier ->
                                Column(mod) {
                                    if (m.quote != null) WaQuote(m.quote, m.outgoing, Modifier.fillMaxWidth())
                                    if (m.quote != null && hasMedia && !pictureInBubble) Spacer(Modifier.height(11.px))
                                    if (hasMedia && !pictureInBubble) WaMediaHeader(m)
                                }
                            }
                        } else null
                        val media: (@Composable (Modifier) -> Unit)? =
                            if (pictureInBubble) { mod: Modifier -> Box(mod) { WaMediaHeader(m) } } else null
                        Box(Modifier.background(if (m.outgoing) p.outgoing else p.incoming, WaBubbleShape(m.outgoing, m.tail))) {
                            when {
                                isCall -> WaCallBody(m)
                                isVoice -> WaVoiceBody(m)
                                m.kind == "TEXT" && m.quote == null && isDeletedPlaceholder(m.text) -> WaDeletedBody(m)
                                else -> WaTextBubbleBody(
                                    text = if (m.kind == "FILE" || m.kind == "STICKER") "" else m.text,
                                    textStyle = if (emojiOnly) emojiStyle(m.text) else WaText.message,
                                    emojiOnly = emojiOnly,
                                    quoted = m.quote != null,
                                    outgoing = m.outgoing,
                                    header = header,
                                    media = media,
                                    meta = { mod -> WaMeta(m.time, m.edited, m.outgoing, m.status, mod) }
                                )
                            }
                        }
                    }
                    if (m.reactions.isNotEmpty()) {
                        WaReactionChip(
                            m.reactions,
                            Modifier
                                .align(if (m.outgoing) Alignment.BottomEnd else Alignment.BottomStart)
                                .offset(x = if (m.outgoing) (-CHIP_EDGE_INSET).px else CHIP_EDGE_INSET.px, y = CHIP_BELOW_BUBBLE.px)
                        )
                    }
                }
                if (forwardable && !m.outgoing) {
                    Spacer(Modifier.width(FORWARD_GAP.px))
                    WaForwardButton(Modifier.offset(y = FORWARD_DY.px))
                }
                }
                if (m.reactions.isNotEmpty()) Spacer(Modifier.height(CHIP_ROW_SPACE.px))
            }
        }
    }
}
