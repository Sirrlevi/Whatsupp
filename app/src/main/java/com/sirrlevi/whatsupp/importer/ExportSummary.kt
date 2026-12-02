package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult

/**
 * What an opened chat file contains, shown before importing so the person can see that calls, voice notes, replies
 * and reactions were really found, and which listed attachments are not inside the zip.
 */
data class ExportSummary(
    val messages: Int,
    val voiceNotes: Int,
    val calls: Int,
    val missedCalls: Int,
    val photos: Int,
    val videos: Int,
    val gifs: Int,
    val stickers: Int,
    val files: Int,
    val replies: Int,
    val reactions: Int,
    val notices: Int,
    /** Attachment names the chat refers to that are not in the zip (every one when the file is plain text). */
    val missingMedia: List<String>,
) {
    /** One readable line such as "214 messages · 6 voice notes · 3 calls (1 missed) · 12 replies". */
    fun describe(): String {
        val parts = ArrayList<String>()
        fun add(count: Int, one: String, many: String = one + "s") {
            if (count > 0) parts += "$count ${if (count == 1) one else many}"
        }
        add(messages, "message")
        add(voiceNotes, "voice note")
        if (calls > 0) parts += "$calls ${if (calls == 1) "call" else "calls"}" + if (missedCalls > 0) " ($missedCalls missed)" else ""
        add(photos, "photo")
        add(videos, "video")
        add(gifs, "GIF")
        add(stickers, "sticker")
        add(files, "file")
        add(replies, "reply", "replies")
        add(reactions, "reaction")
        add(notices, "notice")
        return parts.joinToString(" · ")
    }

    /** Empty when nothing is missing. */
    fun describeMissing(): String {
        if (missingMedia.isEmpty()) return ""
        val shown = missingMedia.take(3).joinToString(", ")
        val more = if (missingMedia.size > 3) " and ${missingMedia.size - 3} more" else ""
        return "${missingMedia.size} attachment(s) named in the chat are not in the file: $shown$more"
    }

    companion object {
        fun of(parsed: ParsedExport, mediaNames: Set<String>, isZip: Boolean): ExportSummary {
            val all = parsed.messages + parsed.systemMessages
            val missing = LinkedHashSet<String>()
            for (m in parsed.messages) {
                val name = m.attachmentName ?: continue
                if (!isZip || name !in mediaNames) missing += name
            }
            return ExportSummary(
                messages = parsed.messages.count { it.kind == ExportKind.TEXT && !it.deleted },
                voiceNotes = all.count { it.kind == ExportKind.AUDIO },
                calls = all.count { it.kind == ExportKind.CALL },
                missedCalls = all.count {
                    it.kind == ExportKind.CALL && CallInfo.decode(it.extra).result.let { r -> r == CallResult.MISSED || r == CallResult.SILENCED }
                },
                photos = all.count { it.kind == ExportKind.IMAGE },
                videos = all.count { it.kind == ExportKind.VIDEO },
                gifs = all.count { it.kind == ExportKind.GIF },
                stickers = all.count { it.kind == ExportKind.STICKER },
                files = all.count { it.kind == ExportKind.FILE },
                replies = all.count { it.replyToText != null },
                reactions = all.count { it.reactions.isNotBlank() },
                notices = parsed.systemMessages.count { it.kind == ExportKind.NOTICE },
                missingMedia = missing.toList(),
            )
        }
    }
}
