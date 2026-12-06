package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import coil.compose.AsyncImage
import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.VoiceInfo
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Call cards, voice notes and the centred notices. Sizes are reference pixels (the 1080-px wide screenshot);
 * they were measured on the call and voice-note bubbles of the user's own screenshots.
 */

private const val CALL_INSET = 11f
private const val CALL_CIRCLE = 110f
private const val CALL_TEXT_X = 166f
private const val CALL_RIGHT_PAD = 34f
private const val CALL_HEIGHT = 175f

/** Phone (or camera) with the little in/out arrow at its top-right corner. */
@Composable
private fun CallGlyph(video: Boolean, outgoing: Boolean, tint: Color) {
    Box(Modifier.size(40.px)) {
        Icon(
            if (video) Icons.Filled.Videocam else Icons.Filled.Call,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-3).px, y = 3.px)
                .size(if (video) 38.px else 40.px)
        )
        Canvas(Modifier.align(Alignment.TopEnd).offset(x = 1.px, y = (-1).px).size(17.px)) {
            val s = size.width / 17f
            val stroke = Stroke(width = 2.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val path = Path()
            if (outgoing) {
                // arrow pointing up and to the right
                path.moveTo(2f * s, 15f * s); path.lineTo(15f * s, 2f * s)
                path.moveTo(6.5f * s, 2f * s); path.lineTo(15f * s, 2f * s); path.lineTo(15f * s, 10.5f * s)
            } else {
                // arrow pointing down and to the left, towards the phone
                path.moveTo(15f * s, 2f * s); path.lineTo(2f * s, 15f * s)
                path.moveTo(2f * s, 6.5f * s); path.lineTo(2f * s, 15f * s); path.lineTo(10.5f * s, 15f * s)
            }
            drawPath(path, tint, style = stroke)
        }
    }
}

/** Missed / silenced video call: a filled camera with the "missed" arrow cut out of it, as in the real app. */
@Composable
private fun MissedVideoGlyph(tint: Color, cut: Color) {
    Canvas(Modifier.size(50.px, 33.px)) {
        val u = size.width / 50f
        drawRoundRect(tint, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(39f * u, 33f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f * u))
        val lens = Path().apply {
            moveTo(38f * u, 12f * u); lineTo(46f * u, 7.5f * u); lineTo(49f * u, 8.5f * u)
            lineTo(49f * u, 24.5f * u); lineTo(46f * u, 25.5f * u); lineTo(38f * u, 21f * u); close()
        }
        drawPath(lens, tint)
        val arrow = Path().apply {
            moveTo(7f * u, 20f * u); lineTo(7f * u, 10.8f * u); lineTo(16.8f * u, 10.8f * u)
            moveTo(7f * u, 10.8f * u); lineTo(20f * u, 23.3f * u); lineTo(32.5f * u, 10f * u)
        }
        drawPath(arrow, cut, style = Stroke(width = 4.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Call card: round icon, "Voice call" / "Missed voice call", the second line, and the time. */
@Composable
internal fun WaCallBody(m: WaBubble) {
    val p = LocalWaPalette.current
    val info = remember(m.extra) { CallInfo.decode(m.extra) }
    val out = m.outgoing
    val tint = when (info.result) {
        CallResult.MISSED, CallResult.SILENCED -> p.callRed
        CallResult.ANSWERED -> p.text
        else -> p.secondary
    }
    val cardColor = if (out) p.quoteOutgoing else p.quoteIncoming
    val circleColor = if (out) p.callCircleOutgoing else p.callCircleIncoming
    val subColor = if (out) p.quoteTextOutgoing else p.metaIncoming
    val metaColor = if (out) p.metaOutgoing else p.metaIncoming
    Layout(
        content = {
            Box(Modifier.layoutId("card").background(cardColor, RoundedCornerShape(20.px)))
            Box(Modifier.layoutId("circle").background(circleColor, CircleShape), contentAlignment = Alignment.Center) {
                if (info.video && (info.result == CallResult.MISSED || info.result == CallResult.SILENCED)) {
                    MissedVideoGlyph(tint, cardColor)
                } else {
                    CallGlyph(info.video, out, tint)
                }
            }
            BasicText(
                info.title(),
                Modifier.layoutId("title"),
                style = WaText.callTitle.copy(color = p.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            BasicText(
                info.subtitle(),
                Modifier.layoutId("sub"),
                style = WaText.callSubtitle.copy(color = subColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Calls never show ticks, so the meta is drawn as an incoming one with the right colour.
            WaMeta(m.time, false, false, m.status, Modifier.layoutId("meta"), colorOverride = metaColor)
        }
    ) { measurables, constraints ->
        val s = density / REFERENCE_DENSITY
        fun r(v: Float) = (v * s).roundToInt()
        fun byId(id: String) = measurables.first { it.layoutId == id }
        val maxW = min(r(BUBBLE_MAX_WIDTH), constraints.maxWidth)
        val textX = r(CALL_TEXT_X)
        val rightPad = r(CALL_RIGHT_PAD)
        val gap = r(36f)
        val textMax = max(0, maxW - textX - rightPad)
        val metaP = byId("meta").measure(Constraints())
        val titleP = byId("title").measure(Constraints(maxWidth = textMax))
        val subP = byId("sub").measure(Constraints(maxWidth = max(0, textMax - gap - metaP.width)))
        val block = max(titleP.width, subP.width + gap + metaP.width)
        val w = min(textX + block + rightPad, maxW)
        val h = r(CALL_HEIGHT)
        val inset = r(CALL_INSET)
        val cardP = byId("card").measure(Constraints.fixed(w - 2 * inset, h - 2 * inset))
        val circleP = byId("circle").measure(Constraints.fixed(r(CALL_CIRCLE), r(CALL_CIRCLE)))
        layout(w, h) {
            cardP.placeRelative(inset, inset)
            circleP.placeRelative(r(33f), r(32f))
            titleP.placeRelative(textX, r(69f) - titleP[LastBaseline])
            subP.placeRelative(textX, r(113f) - subP[LastBaseline])
            metaP.placeRelative(w - rightPad - metaP.width, r(130f) - metaP[LastBaseline])
        }
    }
}

private const val VOICE_W = 870f
private const val VOICE_H = 170f

/** Deterministic made-up waveform: the same message always gets the same bars. */
internal fun voiceBars(seed: Int, count: Int): FloatArray {
    val rnd = java.util.Random(seed.toLong() * 31L + 7L)
    val raw = FloatArray(count) { 0.15f + 0.85f * rnd.nextFloat() }
    // light smoothing so neighbouring bars look like speech rather than noise
    return FloatArray(count) { i ->
        val a = raw[max(0, i - 1)]
        val b = raw[i]
        val c = raw[min(count - 1, i + 1)]
        (0.25f * a + 0.5f * b + 0.25f * c).coerceIn(0.14f, 1f)
    }
}

/** Voice note: avatar with a mic badge, play button, waveform, length, time and ticks. */
@Composable
internal fun WaVoiceBody(m: WaBubble) {
    val p = LocalWaPalette.current
    val info = remember(m.extra) { VoiceInfo.decode(m.extra) }
    val out = m.outgoing
    val bubbleColor = if (out) p.outgoing else p.incoming
    val badge = when {
        info.played -> p.tickRead
        out -> p.secondary
        else -> p.green
    }
    val barColor = if (out) p.voiceBarOutgoing else p.voiceBarIncoming
    val metaColor = if (out) p.metaOutgoing else p.metaIncoming
    val seed = remember(m.id) { m.id.hashCode() }

    val avatarX = if (out) 22f else VOICE_W - 22f - 131f
    val playCx = if (out) 239f else 100f
    val waveX = if (out) 315f else 176f
    val waveEnd = if (out) 840f else 660f
    val metaRight = if (out) VOICE_W - 24f else waveEnd - 10f

    Column(Modifier.width(VOICE_W.px)) {
        if (m.quote != null) {
            Box(Modifier.padding(start = QUOTE_INSET_L.px, top = QUOTE_INSET_T.px, end = QUOTE_INSET_R.px)) {
                WaQuote(m.quote, out, Modifier.fillMaxWidth())
            }
        }
        Box(Modifier.fillMaxWidth().height(VOICE_H.px)) {
            // avatar
            val avatarMod = Modifier.offset(x = avatarX.px, y = 19.px).size(131.px).clip(CircleShape)
            val avatarUri = if (out) m.myAvatarUri else m.peerAvatarUri
            if (!avatarUri.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = avatarMod
                )
            } else {
                Box(
                    avatarMod.background(if (out) p.voiceAvatarMeBg else p.avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = null,
                        tint = if (out) p.voiceAvatarMeFg else p.avatarFg,
                        modifier = Modifier.size(84.px)
                    )
                }
            }
            // mic badge with a halo in the bubble colour
            val micX = avatarX + 108.5f - 22f
            Icon(
                Icons.Filled.Mic, contentDescription = null, tint = bubbleColor,
                modifier = Modifier.offset(x = (micX - 6f).px, y = 83.px).size(81.px)
            )
            Icon(
                Icons.Filled.Mic, contentDescription = null, tint = badge,
                modifier = Modifier.offset(x = micX.px, y = 89.px).size(69.px)
            )
            // play
            Icon(
                Icons.Filled.PlayArrow, contentDescription = null, tint = p.secondary,
                modifier = Modifier.offset(x = (playCx - 50f).px, y = 28.5f.px).size(100.px)
            )
            // dot + waveform
            Canvas(Modifier.offset(x = waveX.px, y = 43.5f.px).size((waveEnd - waveX).px, 68.px)) {
                val s = density / REFERENCE_DENSITY
                val dotD = 33f * s
                drawCircle(badge, radius = dotD / 2f, center = Offset(dotD / 2f, size.height / 2f))
                val barW = 5f * s
                val start = dotD + 4f * s
                val usable = size.width - start - barW
                val count = max(8, (usable / (13.3f * s)).toInt() + 1)
                val bars = voiceBars(seed, count)
                val pitch = usable / (count - 1)
                for (i in 0 until count) {
                    val bh = size.height * bars[i]
                    val x = start + barW / 2f + i * pitch
                    drawLine(
                        barColor,
                        Offset(x, (size.height - bh) / 2f),
                        Offset(x, (size.height + bh) / 2f),
                        strokeWidth = barW,
                        cap = StrokeCap.Round
                    )
                }
            }
            // length and time
            BasicText(
                info.clock(),
                style = WaText.time.copy(color = metaColor),
                modifier = Modifier.baselineAt(waveX, 155f)
            )
            WaMeta(
                m.time, m.edited, out, m.status,
                Modifier.baselineAt(metaRight, 155f, rightAligned = true),
            )
        }
    }
}

/** Places a single-line child so its last baseline sits at [baselineY] and its left (or right) edge at [x]. */
private fun Modifier.baselineAt(x: Float, baselineY: Float, rightAligned: Boolean = false): Modifier =
    this.then(
        Modifier.layout { measurable, constraints ->
            val s = density / REFERENCE_DENSITY
            val placeable = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
            val baseline = placeable[LastBaseline]
            layout(0, 0) {
                val left = (x * s).roundToInt() - if (rightAligned) placeable.width else 0
                placeable.placeRelative(left, (baselineY * s).roundToInt() - baseline)
            }
        }
    )

/** Centred notice: the yellow "Messages and calls are end-to-end encrypted" box, or a plain grey chip. */
@Composable
internal fun WaNoticeRow(
    text: String,
    style: String,
    gapAbove: Float,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val p = LocalWaPalette.current
    val encryption = style == NoticeInfo.ENCRYPTION
    val color = if (encryption) p.noticeText else p.metaIncoming
    val bg = if (encryption) p.noticeBg else p.pill
    Box(
        modifier
            .fillMaxWidth()
            .background(if (selected) p.green.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(18.px))
            .padding(top = gapAbove.px, start = 48.px, end = 48.px)
            .then(
                if (onClick != null || onLongClick != null) Modifier.pointerInput(onClick, onLongClick) {
                    detectTapGestures(onTap = { onClick?.invoke() }, onLongPress = { onLongClick?.invoke() })
                } else Modifier
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            Modifier
                .widthIn(max = 851.px)
                .background(bg, RoundedCornerShape(30.px))
                .padding(horizontal = if (encryption) 64.px else 40.px, vertical = if (encryption) 20.px else 16.px)
        ) {
            if (encryption) {
                val annotated = remember(text) {
                    buildAnnotatedString {
                        appendInlineContent("lock", "🔒")
                        append(" ")
                        append(text)
                    }
                }
                BasicText(
                    annotated,
                    style = WaText.notice.copy(color = color, textAlign = TextAlign.Center),
                    inlineContent = mapOf(
                        "lock" to InlineTextContent(
                            Placeholder(30.spx, 34.spx, PlaceholderVerticalAlign.TextCenter)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = color, modifier = Modifier.size(26.px))
                        }
                    )
                )
            } else {
                WaEmojiText(text, style = WaText.notice.copy(color = color, textAlign = TextAlign.Center), emojiScale = 1.0f)
            }
        }
    }
}
