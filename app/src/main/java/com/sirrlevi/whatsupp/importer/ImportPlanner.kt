package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.ReplyRefs
import com.sirrlevi.whatsupp.chat.VoiceInfo
import com.sirrlevi.whatsupp.data.MessageEntity
import java.util.UUID

data class ImportOptions(
    /** The participant who is the person using this app: their lines become sent (right-hand) messages. */
    val meName: String,
    /** Tick state given to the sent messages that carry no tick tag of their own: SENT, DELIVERED or READ (blue). */
    val outgoingStatus: String = "READ",
    /** Keep a text stand-in for media the export left out. Off: such lines are dropped. */
    val keepOmittedMedia: Boolean = false,
    /** Keep a "This message was deleted" bubble. */
    val keepDeletedPlaceholders: Boolean = true,
    /** Keep lines without a sender: the encryption notice, "Sam joined", missed calls. Off: they are dropped. */
    val keepNotices: Boolean = true,
    val newId: () -> String = { UUID.randomUUID().toString() },
)

data class ImportPlan(
    val messages: List<MessageEntity>,
    val skippedOmittedMedia: Int,
    val skippedEmpty: Int,
    val attachedMedia: Int,
    /** System lines left out because [ImportOptions.keepNotices] was off. */
    val skippedNotices: Int = 0,
    /** Replies whose quoted message could not be found in the file, so they became ordinary messages. */
    val unresolvedReplies: Int = 0,
)

/** Turns parsed export lines into chat messages for one contact. Pure, so it can be tested. */
object ImportPlanner {
    /** A message that was created, as a reply can point at it. */
    private class Candidate(val id: String, val sender: String, val keys: List<String>)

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
        val lines = if (parsed.systemMessages.isEmpty()) parsed.messages else (parsed.messages + parsed.systemMessages).sortedBy { it.index }
        val out = ArrayList<MessageEntity>(lines.size)
        val candidates = ArrayList<Candidate>()
        var skippedOmitted = 0
        var skippedEmpty = 0
        var skippedNotices = 0
        var unresolved = 0
        var attached = 0
        var last = Long.MIN_VALUE

        for (m in lines) {
            val outgoing = !m.system && m.sender == options.meName
            var body = m.body
            var kind = "TEXT"
            var uri: String? = null
            var extra = ""

            when (m.kind) {
                ExportKind.NOTICE -> {
                    if (!options.keepNotices) { skippedNotices++; continue }
                    kind = "NOTICE"
                    extra = m.extra.ifBlank { NoticeInfo.INFO }
                }
                ExportKind.CALL -> {
                    if (m.system && !options.keepNotices) { skippedNotices++; continue }
                    kind = "CALL"
                    body = ""
                    extra = CallInfo.decode(m.extra).forDirection(outgoing).encode()
                }
                else -> {
                    if (m.deleted) {
                        if (!options.keepDeletedPlaceholders) { skippedEmpty++; continue }
                        body = if (outgoing) "You deleted this message" else "This message was deleted"
                    } else if (m.omitted) {
                        if (!options.keepOmittedMedia) { skippedOmitted++; continue }
                        body = when (m.kind) {
                            ExportKind.IMAGE -> "Photo"
                            ExportKind.VIDEO -> "Video"
                            ExportKind.AUDIO -> "Voice message"
                            ExportKind.GIF -> "GIF"
                            ExportKind.STICKER -> "Sticker"
                            else -> "Document"
                        }
                    } else if (m.attachmentName != null) {
                        val stored = attachmentFor(m.attachmentName)
                        if (stored == null) {
                            if (m.kind == ExportKind.AUDIO && VoiceInfo.decode(m.extra).seconds > 0) {
                                // The sound file is not there, but the export told how long the voice note was.
                                kind = "AUDIO"
                                extra = m.extra
                            } else {
                                if (!options.keepOmittedMedia) { skippedOmitted++; continue }
                                body = if (m.body.isNotBlank()) m.body else m.attachmentName
                            }
                        } else {
                            attached++
                            uri = stored
                            kind = when (m.kind) {
                                ExportKind.IMAGE -> "IMAGE"
                                ExportKind.VIDEO -> "VIDEO"
                                ExportKind.AUDIO -> "AUDIO"
                                ExportKind.GIF -> "GIF"
                                ExportKind.STICKER -> "STICKER"
                                else -> "FILE"
                            }
                            if (kind == "AUDIO") extra = m.extra
                            body = if (kind == "FILE" && m.body.isBlank()) m.attachmentName else m.body
                        }
                    } else if (m.kind == ExportKind.AUDIO) {
                        // "<Voice message (0:42)>": a voice note that has a length but no file.
                        kind = "AUDIO"
                        extra = m.extra
                    }

                    if (kind == "TEXT" && body.isBlank()) { skippedEmpty++; continue }
                }
            }

            val plainBody = body
            if (!outgoing && isGroup && kind == "TEXT" && !m.deleted) body = "${m.sender}: $body"

            // Keep the file order for lines written in the same minute: the screen sorts by time only.
            val timestamp = if (m.timestamp <= last) last + 1 else m.timestamp
            last = timestamp

            val id = options.newId()
            var replyToId: String? = null
            if (m.replyToText != null && kind != "NOTICE") {
                replyToId = findReplyTarget(candidates, m.replyToSender, m.replyToText)
                if (replyToId == null) unresolved++
            }

            out += MessageEntity(
                id = id,
                contactId = contactId,
                body = body,
                kind = kind,
                attachmentUri = uri,
                outgoing = outgoing,
                timestamp = timestamp,
                status = if (outgoing && kind != "CALL" && kind != "NOTICE") (m.status ?: options.outgoingStatus) else "READ",
                replyToId = replyToId,
                edited = m.edited,
                reactions = if (kind == "NOTICE") "" else m.reactions,
                extra = extra,
            )

            if (kind != "NOTICE") {
                val keys = LinkedHashSet<String>()
                keys += ReplyRefs.quoteText(plainBody, kind, extra)
                keys += ReplyRefs.quoteText(body, kind, extra)
                candidates += Candidate(id, m.sender, keys.toList())
            }
        }
        return ImportPlan(out, skippedOmitted, skippedEmpty, attached, skippedNotices, unresolved)
    }

    /** The latest earlier message that wrote [sender] and whose quote text is [text]; looser matches come second. */
    private fun findReplyTarget(candidates: List<Candidate>, sender: String?, text: String): String? {
        val quote = ReplyRefs.normalize(text)
        if (quote.isEmpty()) return null
        fun find(sameSenderOnly: Boolean, loose: Boolean): String? {
            for (i in candidates.indices.reversed()) {
                val c = candidates[i]
                if (sameSenderOnly && c.sender != sender) continue
                val hit = c.keys.any { if (loose) ReplyRefs.matchesLoosely(quote, it) else ReplyRefs.matches(quote, it) }
                if (hit) return c.id
            }
            return null
        }
        return find(true, false) ?: find(false, false) ?: find(true, true)
    }
}
