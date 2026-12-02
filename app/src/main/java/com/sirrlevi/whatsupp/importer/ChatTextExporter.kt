package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.ReplyRefs
import com.sirrlevi.whatsupp.chat.VoiceInfo
import com.sirrlevi.whatsupp.data.MessageEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes a chat as the plain text layout of WhatsApp's "Export chat" so it can be read again by [WhatsAppExportParser].
 *
 * Everything WhatsApp's own layout cannot say goes into small tags at the end of the message line:
 *
 * ```
 * 01/12/2026, 9:41 pm - Sam: Haan dekha <In reply to You: kal milte hain?> <Reactions: 👍 ❤️>
 * 01/12/2026, 9:42 pm - You: <Voice call (3 mins)> <Duration 3:05>
 * 01/12/2026, 9:43 pm - Sam: <Missed video call>
 * 01/12/2026, 9:44 pm - You: <Voice message (0:42)> <Unplayed>
 * 01/12/2026, 9:45 pm - You: PTT-20261201-WA0001.opus (file attached) <Duration 0:42>
 * 01/12/2026, 9:45 pm - Messages and calls are end-to-end encrypted. No one outside of this chat, ...
 * ```
 *
 * Sent messages that are not read yet end with `<Sent>` or `<Delivered>`; read ones carry no tick tag.
 */
object ChatTextExporter {
    fun fileName(contactName: String, extension: String): String {
        val safe = contactName.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").trim().ifBlank { "Chat" }
        return "Whatsupp Chat with $safe.$extension"
    }

    /** Names are written inside `<In reply to Name: text>`, so they may not hold angle brackets or ": ". */
    private fun tagSafe(name: String): String =
        name.replace('<', '‹').replace('>', '›').replace(": ", " ").replace('\n', ' ').trim()

    /**
     * @param mediaNameFor the file name this message's attachment gets inside the export, or null when no file is shipped
     *   (the line then reads "<Media omitted>", or "<Voice message (0:42)>" for a voice note that has a length).
     */
    fun toText(
        messages: List<MessageEntity>,
        myName: String,
        contactName: String,
        mediaNameFor: (MessageEntity) -> String? = { null },
    ): String {
        val date = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
        val time = SimpleDateFormat("h:mm a", Locale.ENGLISH)
        val byId = messages.associateBy { it.id }
        val sb = StringBuilder()
        for (m in messages.sortedBy { it.timestamp }) {
            if (m.isDeleted) continue
            val whenText = Date(m.timestamp).let { "${date.format(it)}, ${time.format(it).lowercase(Locale.ENGLISH)}" }

            if (m.kind == "NOTICE") {
                val text = NoticeInfo.exportText(m.body, m.extra).replace(Regex("\\s+"), " ").trim()
                if (text.isEmpty()) continue
                // A colon would make the line look like "Name: text", so such notices are wrapped.
                val line = if (':' in text || CallInfo.parseExportLabel(text) != null) "<Notice $text>" else text
                sb.append(whenText).append(" - ").append(line).append('\n')
                continue
            }

            val who = if (m.outgoing) myName else contactName
            var durationTag: String? = null
            var unplayed = false
            val line = when (m.kind) {
                "IMAGE", "VIDEO", "GIF", "STICKER", "AUDIO", "FILE" -> {
                    val name = mediaNameFor(m)
                    val voice = if (m.kind == "AUDIO") VoiceInfo.decode(m.extra) else null
                    val first = when {
                        name != null -> {
                            if (voice != null && voice.seconds > 0) durationTag = "<Duration ${voice.clock()}>"
                            "$name (file attached)"
                        }
                        voice != null && voice.seconds > 0 -> "<Voice message (${voice.clock()})>"
                        m.kind == "GIF" -> "<GIF omitted>"
                        m.kind == "STICKER" -> "<Sticker omitted>"
                        else -> "<Media omitted>"
                    }
                    if (voice != null && !voice.played) unplayed = true
                    if (m.body.isNotBlank() && m.kind != "FILE" && m.kind != "STICKER") "$first\n${m.body}" else first
                }
                "CALL" -> {
                    val info = CallInfo.decode(m.extra).forDirection(m.outgoing)
                    // "3 mins" cannot say 3:05, so such calls also carry their exact length.
                    if (info.result == CallResult.ANSWERED && info.seconds >= 60 && info.seconds % 60 != 0) {
                        durationTag = "<Duration ${VoiceInfo.clock(info.seconds)}>"
                    }
                    "<${info.exportLabel()}>"
                }
                else -> m.body
            }
            sb.append(whenText).append(" - ").append(who).append(": ").append(line)

            val target = m.replyToId?.let { byId[it] }
            if (target != null && target.kind != "NOTICE") {
                val targetName = tagSafe(if (target.outgoing) myName else contactName)
                val quote = ReplyRefs.quoteText(target.body, target.kind, target.extra)
                if (quote.isNotEmpty()) sb.append(" <In reply to ").append(targetName).append(": ").append(quote).append('>')
            }
            val reactions = m.reactions.split('|').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (reactions.isNotEmpty()) {
                sb.append(" <Reactions: ").append(reactions.joinToString(" ") { it.replace('<', ' ').replace('>', ' ') }).append('>')
            }
            if (durationTag != null) sb.append(' ').append(durationTag)
            if (unplayed) sb.append(" <Unplayed>")
            if (m.outgoing && m.kind != "CALL") {
                when (m.status) {
                    "SENT" -> sb.append(" <Sent>")
                    "DELIVERED" -> sb.append(" <Delivered>")
                }
            }
            if (m.edited) sb.append(" <This message was edited>")
            sb.append('\n')
        }
        return sb.toString()
    }
}
