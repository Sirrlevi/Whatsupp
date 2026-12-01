package com.sirrlevi.whatsupp.ui

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.VoiceInfo
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ChatFormatting {
    fun preview(body: String, kind: String, extra: String = ""): String = when (kind) {
        "IMAGE" -> if (body.isBlank()) "Photo" else "Photo · $body"
        "VIDEO" -> "Video"
        "GIF" -> "GIF"
        "STICKER" -> "Sticker"
        "AUDIO" -> voiceLabel(extra)
        "CALL" -> CallInfo.decode(extra).title()
        "NOTICE" -> NoticeInfo.text(body, extra).replace('\n', ' ').trim()
        "FILE" -> if (body.isBlank()) "Document" else body
        else -> body.replace('\n', ' ').trim().ifBlank { "No messages yet" }
    }.let { if (it.length > 48) it.take(45) + "…" else it }

    /** "Voice message (0:42)", or plain "Voice message" while the length is unknown. */
    private fun voiceLabel(extra: String): String {
        val seconds = VoiceInfo.decode(extra).seconds
        return if (seconds > 0) "Voice message (${VoiceInfo.clock(seconds)})" else "Voice message"
    }

    fun time(timestamp: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))

    /** Time under a chat bubble: always "6:42 PM" with upper-case AM/PM, whatever the phone language is. */
    fun bubbleTime(timestamp: Long): String = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(timestamp))

    /** Time at the right of a chat list line: the clock today, "Yesterday", the weekday this week, else dd/MM/yy. */
    fun listTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        fun startOfDay(t: Long): Long = Calendar.getInstance().apply {
            timeInMillis = t
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val days = Math.round((startOfDay(now) - startOfDay(timestamp)) / 86_400_000.0)
        return when {
            days == 0L -> bubbleTime(timestamp)
            days == 1L -> "Yesterday"
            days in 2L..6L -> SimpleDateFormat("EEEE", Locale.ENGLISH).format(Date(timestamp))
            else -> SimpleDateFormat("dd/MM/yy", Locale.ENGLISH).format(Date(timestamp))
        }
    }

    /** Text of the grey reply block above a bubble: the message itself, or a label for photos, videos and files. */
    fun quotePreview(body: String, kind: String, extra: String = ""): String = when (kind) {
        "IMAGE" -> body.ifBlank { "Photo" }
        "VIDEO" -> body.ifBlank { "Video" }
        "GIF" -> body.ifBlank { "GIF" }
        "STICKER" -> body.ifBlank { "Sticker" }
        "AUDIO" -> voiceLabel(extra)
        "CALL" -> CallInfo.decode(extra).title()
        "NOTICE" -> NoticeInfo.text(body, extra).trim()
        "FILE" -> body.ifBlank { "Document" }
        else -> body.trim().ifBlank { "Message" }
    }

    fun dateLabel(timestamp: Long): String = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(timestamp))

    /** Label of the date chip above a day of messages: "Today", "Yesterday", or the full date. */
    fun dayChip(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        fun startOfDay(t: Long): Long = Calendar.getInstance().apply {
            timeInMillis = t
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val days = Math.round((startOfDay(now) - startOfDay(timestamp)) / 86_400_000.0)
        return when (days) {
            0L -> "Today"
            1L -> "Yesterday"
            else -> dateLabel(timestamp)
        }
    }

    fun dateTimeForEditor(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestamp))

    fun parseDateTime(value: String, fallback: Long = System.currentTimeMillis()): Long = try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { isLenient = false }.parse(value.trim())?.time ?: fallback
    } catch (_: Exception) {
        fallback
    }

    fun reactions(raw: String): List<String> = raw.split('|').filter { it.isNotBlank() }.distinct()

    fun toggleReaction(raw: String, emoji: String): String {
        val current = reactions(raw).toMutableList()
        if (emoji in current) current.remove(emoji) else current.add(emoji)
        return current.joinToString("|")
    }
}
