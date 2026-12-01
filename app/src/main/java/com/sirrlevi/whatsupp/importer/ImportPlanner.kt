package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.data.MessageEntity
import java.util.UUID

data class ImportOptions(
    /** The participant who is the person using this app: their lines become sent (right-hand) messages. */
    val meName: String,
    /** Tick state given to the sent messages: SENT, DELIVERED or READ (blue). */
    val outgoingStatus: String = "READ",
    /** Keep a text stand-in for media the export left out. Off: such lines are dropped. */
    val keepOmittedMedia: Boolean = false,
    /** Keep a "This message was deleted" bubble. */
    val keepDeletedPlaceholders: Boolean = true,
    val newId: () -> String = { UUID.randomUUID().toString() },
)

data class ImportPlan(
    val messages: List<MessageEntity>,
    val skippedOmittedMedia: Int,
    val skippedEmpty: Int,
    val attachedMedia: Int,
)

/** Turns parsed export lines into chat messages for one contact. Pure, so it can be tested. */
object ImportPlanner {
    /**
     * @param attachmentFor gives the stored location (a URI string) of an attachment that came with the export, or null
     *   when the file is not there. Called once per attachment line.
     */
    fun plan(
        parsed: ParsedExport,
        contactId: String,
        options: ImportOptions,
        attachmentFor: (String) -> String? = { null },
    ): ImportPlan {
        val others = parsed.participants.map { it.name }.filter { it != options.meName }
        val isGroup = others.size > 1
        val out = ArrayList<MessageEntity>(parsed.messages.size)
        var skippedOmitted = 0
        var skippedEmpty = 0
        var attached = 0
        var last = Long.MIN_VALUE

        for (m in parsed.messages) {
            val outgoing = m.sender == options.meName
            var body = m.body
            var kind = "TEXT"
            var uri: String? = null

            if (m.deleted) {
                if (!options.keepDeletedPlaceholders) { skippedEmpty++; continue }
                body = if (outgoing) "You deleted this message" else "This message was deleted"
            } else if (m.omitted) {
                if (!options.keepOmittedMedia) { skippedOmitted++; continue }
                body = when (m.kind) {
                    ExportKind.IMAGE -> "Photo"
                    ExportKind.VIDEO -> "Video"
                    ExportKind.AUDIO -> "Voice message"
                    else -> "Document"
                }
            } else if (m.attachmentName != null) {
                val stored = attachmentFor(m.attachmentName)
                if (stored == null) {
                    if (!options.keepOmittedMedia) { skippedOmitted++; continue }
                    body = if (m.body.isNotBlank()) m.body else m.attachmentName
                } else {
                    attached++
                    uri = stored
                    kind = when (m.kind) {
                        ExportKind.IMAGE -> "IMAGE"
                        ExportKind.VIDEO -> "VIDEO"
                        ExportKind.AUDIO -> "AUDIO"
                        else -> "FILE"
                    }
                    body = if (kind == "FILE" && m.body.isBlank()) m.attachmentName else m.body
                }
            }

            if (kind == "TEXT" && body.isBlank()) { skippedEmpty++; continue }
            if (!outgoing && isGroup && kind == "TEXT" && !m.deleted) body = "${m.sender}: $body"

            // Keep the file order for lines written in the same minute: the screen sorts by time only.
            val timestamp = if (m.timestamp <= last) last + 1 else m.timestamp
            last = timestamp

            out += MessageEntity(
                id = options.newId(),
                contactId = contactId,
                body = body,
                kind = kind,
                attachmentUri = uri,
                outgoing = outgoing,
                timestamp = timestamp,
                status = if (outgoing) options.outgoingStatus else "READ",
                edited = m.edited,
            )
        }
        return ImportPlan(out, skippedOmitted, skippedEmpty, attached)
    }
}
