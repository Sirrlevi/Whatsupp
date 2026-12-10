package com.sirrlevi.whatsupp.ui

import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.data.MessageEntity

/** Vertical gaps in reference pixels: tight inside a run from one sender, wider when the sender changes. */
// Vertical gaps between chat rows (reference pixels, measured on 1080 px wide screenshots).
private const val GAP_SAME_SIDE = 8f
private const val GAP_NEW_RUN = 30f
/**
 * After a lone emoji, or a photo / sticker on the wallpaper, the next run starts 23.45 px below its time pill (measured
 * on the reference screenshots).
 */
private const val GAP_NEW_RUN_AFTER_FLOATING = 23.45f
/** A photo, video or GIF on the wallpaper starts 37.6 px below the row above, a sticker 26.2 px (measured). */
private const val GAP_BEFORE_PHOTO = 37.6f
private const val GAP_BEFORE_STICKER = 26.2f
private const val GAP_AFTER_DAY = 42f
private const val GAP_NOTICE = 40f

/**
 * Turns the stored messages of one chat into list rows: a date chip whenever the day changes, then the bubbles.
 * Deleted messages are skipped. The tail is drawn only on the first bubble of a run from the same sender.
 */
internal fun buildChatItems(
    messages: List<MessageEntity>,
    contactName: String,
    now: Long = System.currentTimeMillis(),
    contactAvatarUri: String? = null,
    myAvatarUri: String? = null
): List<WaChatItem> {
    val byId = messages.associateBy { it.id }
    val items = ArrayList<WaChatItem>(messages.size + 4)
    var previous: MessageEntity? = null
    var previousDay: String? = null
    for (message in messages) {
        if (message.isDeleted) continue
        val day = ChatFormatting.dateLabel(message.timestamp)
        val newDay = day != previousDay
        if (newDay) items.add(WaChatItem.Day(ChatFormatting.dayChip(message.timestamp, now)))
        if (message.kind == "NOTICE") {
            items.add(
                WaChatItem.Notice(
                    id = message.id,
                    text = NoticeInfo.text(message.body, message.extra),
                    style = NoticeInfo.styleOf(message.extra),
                    gapAbove = GAP_NOTICE
                )
            )
            previous = message
            previousDay = day
            continue
        }
        // Call cards always start a new run (they carry their own tail), and so does whatever follows a notice.
        val sameRun = !newDay && previous != null && previous.outgoing == message.outgoing &&
            previous.kind != "CALL" && message.kind != "CALL" && previous.kind != "NOTICE"
        val quoted = message.replyToId?.let { byId[it] }
        val floating = isFloatingMedia(message.kind, quoted != null, message.body)
        val before = previous
        val beforeQuoted = before?.replyToId?.let { byId[it] } != null
        val afterFloating = before != null && before.kind != "NOTICE" &&
            (isLoneEmoji(before.kind, beforeQuoted, before.body) || isFloatingMedia(before.kind, beforeQuoted, before.body))
        items.add(
            WaChatItem.Msg(
                WaBubble(
                    id = message.id,
                    outgoing = message.outgoing,
                    text = message.body,
                    kind = message.kind,
                    attachmentUri = message.attachmentUri,
                    time = ChatFormatting.bubbleTime(message.timestamp),
                    status = message.status,
                    edited = message.edited,
                    reactions = ChatFormatting.reactions(message.reactions),
                    quote = quoted?.let {
                        WaQuote(
                            title = if (it.outgoing) "You" else contactName,
                            fromMe = it.outgoing,
                            text = ChatFormatting.quotePreview(it.body, it.kind, it.extra),
                            kind = it.kind,
                            thumbnailUri = if (it.kind in setOf("IMAGE", "GIF", "STICKER")) it.attachmentUri else null
                        )
                    },
                    tail = !sameRun,
                    gapAbove = when {
                        floating -> if (message.kind == "STICKER") GAP_BEFORE_STICKER else GAP_BEFORE_PHOTO
                        newDay || previous == null -> GAP_AFTER_DAY
                        sameRun -> GAP_SAME_SIDE
                        afterFloating -> GAP_NEW_RUN_AFTER_FLOATING
                        else -> GAP_NEW_RUN
                    },
                    extra = message.extra,
                    peerAvatarUri = contactAvatarUri,
                    myAvatarUri = myAvatarUri
                )
            )
        )
        previous = message
        previousDay = day
    }
    return items
}
