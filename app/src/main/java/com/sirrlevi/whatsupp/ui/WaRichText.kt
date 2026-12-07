package com.sirrlevi.whatsupp.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.isSpecified
import kotlin.math.ceil
import kotlin.math.max

/**
 * Message text with WhatsApp emoji artwork, laid out line by line so that what is measured is exactly what is drawn.
 *
 * Plain Compose text keeps every line at one fixed height and measures an emoji as a system glyph, so it can neither
 * size the emoji like WhatsApp nor make the line that holds one taller. Here the text is wrapped once (emoji are
 * reserved as square boxes), then each line is laid out on its own with the height it should have, and the artwork
 * is painted into the reserved boxes.
 */
internal class EmojiMetrics(
    /** Width and height reserved for one emoji inside a line (device pixels). */
    val boxPx: Float,
    /** Size the artwork is painted at, centred in its box. */
    val imagePx: Float,
    /** How much taller a line that holds an emoji is than a plain line. */
    val lineExtraPx: Float,
    /** Vertical nudge of the artwork (positive is down). */
    val dyPx: Float,
    /** Horizontal nudge of the artwork (positive is right). */
    val dxPx: Float = 0f
)

internal class RichLine(
    val layout: TextLayoutResult,
    val top: Float,
    val baseline: Float,
    val height: Float,
    val right: Float,
    val emoji: List<Pair<String, Rect>>
)

internal class RichTextLayout(
    val lines: List<RichLine>,
    /** Width of the longest line, rounded up: the bubble shrinks to this, like WhatsApp's. */
    val width: Int,
    val height: Float,
    /** For a plain line of this style: the part above the baseline and the part below it. */
    val refAscent: Float,
    val refDescent: Float
)

/** Carries the last measured layout from the measure pass to the draw pass of the same node. */
internal class RichTextHolder {
    var layout: RichTextLayout? = null
    var metrics: EmojiMetrics? = null
}

internal fun layoutRichText(
    text: String,
    spans: List<EmojiSpan>,
    measurer: TextMeasurer,
    style: TextStyle,
    maxWidth: Int,
    metrics: EmojiMetrics,
    density: Density,
    layoutDirection: LayoutDirection
): RichTextLayout {
    val boxSp = with(density) { metrics.boxPx.toSp() }
    val placeholder = Placeholder(boxSp, boxSp, PlaceholderVerticalAlign.TextCenter)
    fun spansIn(from: Int, to: Int) = spans.filter { it.start >= from && it.end <= to }
    fun placeholdersFor(inLine: List<EmojiSpan>, from: Int) =
        inLine.map { AnnotatedString.Range(placeholder, it.start - from, it.end - from) }

    val whole = spansIn(0, text.length)
    val full = measurer.measure(
        text = AnnotatedString(text),
        style = style,
        softWrap = true,
        placeholders = placeholdersFor(whole, 0),
        constraints = Constraints(maxWidth = maxWidth),
        layoutDirection = layoutDirection,
        density = density
    )
    val ref = measurer.measure(
        text = AnnotatedString("x"),
        style = style,
        softWrap = false,
        maxLines = 1,
        constraints = Constraints(),
        layoutDirection = layoutDirection,
        density = density
    )
    val refAscent = ref.getLineBaseline(0) - ref.getLineTop(0)
    val refHeight = ref.getLineBottom(0) - ref.getLineTop(0)

    val baseLineHeight = if (style.lineHeight.isSpecified) with(density) { style.lineHeight.toPx() } else refHeight
    val emojiLineStyle = if (metrics.lineExtraPx > 0f && style.lineHeight.isSpecified) {
        style.copy(
            lineHeight = with(density) { (baseLineHeight + metrics.lineExtraPx).toSp() },
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None
            )
        )
    } else style

    val lines = ArrayList<RichLine>(full.lineCount)
    var top = 0f
    var widest = 0f
    for (i in 0 until full.lineCount) {
        val start = full.getLineStart(i)
        val end = full.getLineEnd(i, visibleEnd = true)
        val inLine = spansIn(start, end)
        val lr = measurer.measure(
            text = AnnotatedString(text.substring(start, end)),
            style = if (inLine.isNotEmpty()) emojiLineStyle else style,
            softWrap = false,
            maxLines = 1,
            placeholders = placeholdersFor(inLine, start),
            constraints = Constraints(),
            layoutDirection = layoutDirection,
            density = density
        )
        val height = lr.getLineBottom(0) - lr.getLineTop(0)
        val rects = lr.placeholderRects
        val emoji = inLine.mapIndexedNotNull { index, span -> rects.getOrNull(index)?.let { span.asset to it } }
        val right = lr.getLineRight(0)
        lines.add(RichLine(lr, top, top + lr.getLineBaseline(0) - lr.getLineTop(0), height, right, emoji))
        top += height
        widest = max(widest, right)
    }
    return RichTextLayout(lines, ceil(widest).toInt(), top, refAscent, refHeight - refAscent)
}

internal fun DrawScope.drawRichText(layout: RichTextLayout, bitmaps: Map<String, ImageBitmap>, metrics: EmojiMetrics) {
    for (line in layout.lines) {
        drawText(textLayoutResult = line.layout, topLeft = Offset(0f, line.top))
        for ((asset, rect) in line.emoji) {
            val image = bitmaps[asset] ?: continue
            val size = metrics.imagePx
            val x = rect.center.x - size / 2f + metrics.dxPx
            val y = line.top + rect.center.y - size / 2f + metrics.dyPx
            withTransform({
                translate(x, y)
                scale(size / image.width, size / image.height, pivot = Offset.Zero)
            }) {
                drawImage(image, filterQuality = FilterQuality.High)
            }
        }
    }
}
