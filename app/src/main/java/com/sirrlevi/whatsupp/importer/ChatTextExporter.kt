package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.data.MessageEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Writes a chat as the plain text layout of WhatsApp's "Export chat" so it can be read again by [WhatsAppExportParser]. */
object ChatTextExporter {
    fun fileName(contactName: String, extension: String): String {
        val safe = contactName.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").trim().ifBlank { "Chat" }
        return "Whatsupp Chat with $safe.$extension"
    }

    /**
     * @param mediaNameFor the file name this message's attachment gets inside the export, or null when no file is shipped
     *   (the line then reads "<Media omitted>").
     */
    fun toText(
        messages: List<MessageEntity>,
        myName: String,
        contactName: String,
        mediaNameFor: (MessageEntity) -> String? = { null },
    ): String {
        val date = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
        val time = SimpleDateFormat("h:mm a", Locale.ENGLISH)
        val sb = StringBuilder()
        for (m in messages.sortedBy { it.timestamp }) {
            if (m.isDeleted) continue
            val whenText = Date(m.timestamp).let { "${date.format(it)}, ${time.format(it).lowercase(Locale.ENGLISH)}" }
            val who = if (m.outgoing) myName else contactName
            val line = when (m.kind) {
                "IMAGE", "VIDEO", "AUDIO", "FILE" -> {
                    val name = mediaNameFor(m)
                    val first = if (name != null) "$name (file attached)" else "<Media omitted>"
                    if (m.body.isNotBlank() && m.kind != "FILE") "$first\n${m.body}" else first
                }
                else -> m.body
            }
            sb.append(whenText).append(" - ").append(who).append(": ").append(line)
            if (m.edited) sb.append(" <This message was edited>")
            sb.append('\n')
        }
        return sb.toString()
    }
}
