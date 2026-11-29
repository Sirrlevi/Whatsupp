package com.sirrlevi.whatsupp.ui

import com.sirrlevi.whatsupp.data.MessageEntity

/** Vertical gaps in reference pixels: tight inside a run from one sender, wider when the sender changes. */
private const val GAP_SAME_SIDE = 4f
private const val GAP_NEW_RUN = 27.5f

/**
 * Turns the stored messages of one chat into list rows: a date chip whenever the day changes, then the bubbles.
 * Deleted messages are skipped. The tail is drawn only on the first bubble of a run from the same sender.
 */
internal fun buildChatItems(
    messages: List<MessageEntity>,
    contactName: String,
    now: Long = System.currentTimeMillis()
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
        val sameRun = !newDay && previous != null && previous.outgoing == message.outgoing
        val quoted = message.replyToId?.let { byId[it] }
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
                            text = ChatFormatting.quotePreview(it.body, it.kind),
                            kind = it.kind,
                            thumbnailUri = if (it.kind == "IMAGE") it.attachmentUri else null
                        )
                    },
                    tail = !sameRun,
                    gapAbove = if (newDay || previous == null) GAP_NEW_RUN else if (sameRun) GAP_SAME_SIDE else GAP_NEW_RUN
                )
            )
        )
        previous = message
        previousDay = day
    }
    return items
}
