package com.sirrlevi.whatsupp.importer

import java.util.Calendar
import java.util.Locale

/** Order of the three date numbers at the start of an exported line. */
enum class DateOrder { DAY_FIRST, MONTH_FIRST, YEAR_FIRST }

/** What an exported line turned into. Only [TEXT], [IMAGE], [VIDEO], [AUDIO] and [FILE] become chat messages. */
enum class ExportKind { TEXT, IMAGE, VIDEO, AUDIO, FILE }

data class ExportMessage(
    val timestamp: Long,
    val sender: String,
    /** Text of the message; for media it is the caption (often empty). */
    val body: String,
    val kind: ExportKind = ExportKind.TEXT,
    /** File name of the attachment as written in the export, when the line pointed at one. */
    val attachmentName: String? = null,
    /** The line said the media was left out of the export ("<Media omitted>"), so there is no file. */
    val omitted: Boolean = false,
    val edited: Boolean = false,
    /** "This message was deleted" and its variants. */
    val deleted: Boolean = false,
)

data class Participant(val name: String, val messages: Int)

data class ParsedExport(
    val messages: List<ExportMessage>,
    /** People who wrote at least one message, most active first. */
    val participants: List<Participant>,
    val dateOrder: DateOrder,
    /** True when every date could be read both ways (all numbers <= 12), so [dateOrder] is only a guess. */
    val dateOrderAmbiguous: Boolean,
    /** Number of lines such as "Messages and calls are end-to-end encrypted" or "X joined" that were left out. */
    val systemLines: Int,
)

/**
 * Reads the text file that WhatsApp's "Export chat" produces, in the layouts of Android
 * (`31/12/2023, 9:41 pm - Name: text`) and iOS (`[31/12/23, 9:41:05 PM] Name: text`), 12 or 24 hour clocks, with
 * messages that continue on the following lines. Pure Kotlin so it can be tested without a phone.
 */
object WhatsAppExportParser {
    private const val MAX_SENDER_LENGTH = 60

    // 1: first number, 2: second number, 3: third number, 4: hour, 5: minute, 6: second, 7: a or p, 8: rest of the line
    private val header = Regex(
        "^\\[?(\\d{1,4})[/.\\-](\\d{1,2})[/.\\-](\\d{1,4}),?\\s+(\\d{1,2})[:.](\\d{2})(?:[:.](\\d{2}))?" +
            "(?:\\s*([AaPp])\\.?\\s?[Mm]\\.?)?\\]?\\s*(?:[-\\u2013\\u2014]\\s+)?(.*)$"
    )
    private val androidAttachment = Regex("^(.+?) \\(file attached\\)(?:\\n(.*))?$", RegexOption.DOT_MATCHES_ALL)
    private val iosAttachment = Regex("^<attached: (.+?)>(?:\\n(.*))?$", RegexOption.DOT_MATCHES_ALL)
    private val omittedLine = Regex(
        "^(?:<media omitted>|<?(image|video|audio|sticker|gif|document|contact card) omitted>?)$",
        RegexOption.IGNORE_CASE
    )
    private val deletedLine = Regex("^(?:this message was deleted|you deleted this message)\\.?$", RegexOption.IGNORE_CASE)
    private const val EDITED_SUFFIX = "<This message was edited>"

    /** Removes the invisible direction marks and odd spaces that WhatsApp puts in exports. */
    internal fun clean(line: String): String {
        val sb = StringBuilder(line.length)
        for (c in line) {
            when (c) {
                '‎', '‏', '‪', '‫', '‬', '‭', '‮', '﻿' -> Unit
                ' ', ' ', ' ' -> sb.append(' ')
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private class RawHeader(
        val a: Int, val b: Int, val c: Int, val aLength: Int,
        val hour: Int, val minute: Int, val second: Int, val meridiem: Char?, val rest: String,
    )

    private class RawMessage(val header: RawHeader, val lines: MutableList<String>)

    /** @param forcedOrder use this date order instead of detecting it (the person picked it). */
    fun parse(text: String, forcedOrder: DateOrder? = null): ParsedExport {
        val raws = ArrayList<RawMessage>()
        for (original in text.split('\n')) {
            val line = clean(original.trimEnd('\r'))
            val match = header.find(line)
            val parsed = match?.let { toHeader(it) }
            if (parsed != null) {
                raws += RawMessage(parsed, mutableListOf(parsed.rest))
            } else if (raws.isNotEmpty()) {
                raws.last().lines += line
            }
        }

        var dayFirstProof = false
        var monthFirstProof = false
        var yearFirst = false
        for (raw in raws) {
            val h = raw.header
            if (h.aLength == 4) yearFirst = true
            else {
                if (h.a > 12) dayFirstProof = true
                if (h.b > 12) monthFirstProof = true
            }
        }
        val detected = when {
            yearFirst -> DateOrder.YEAR_FIRST
            monthFirstProof && !dayFirstProof -> DateOrder.MONTH_FIRST
            else -> DateOrder.DAY_FIRST
        }
        val order = forcedOrder ?: detected
        val ambiguous = !yearFirst && !dayFirstProof && !monthFirstProof

        val messages = ArrayList<ExportMessage>()
        var system = 0
        for (raw in raws) {
            val timestamp = toTimestamp(raw.header, order) ?: continue
            val full = raw.lines.joinToString("\n").trimEnd('\n', ' ')
            val split = splitSender(full)
            if (split == null) {
                system++
                continue
            }
            messages += classify(timestamp, split.first, split.second)
        }

        val counts = LinkedHashMap<String, Int>()
        for (m in messages) counts[m.sender] = (counts[m.sender] ?: 0) + 1
        val people = counts.entries.sortedByDescending { it.value }.map { Participant(it.key, it.value) }
        return ParsedExport(messages, people, order, ambiguous, system)
    }

    private fun toHeader(match: MatchResult): RawHeader? {
        val g = match.groupValues
        val a = g[1].toIntOrNull() ?: return null
        val b = g[2].toIntOrNull() ?: return null
        val c = g[3].toIntOrNull() ?: return null
        val hour = g[4].toIntOrNull() ?: return null
        val minute = g[5].toIntOrNull() ?: return null
        val second = g[6].toIntOrNull() ?: 0
        val meridiem = g[7].firstOrNull()?.lowercaseChar()
        if (minute > 59 || second > 59) return null
        if (meridiem != null && (hour < 1 || hour > 12)) return null
        if (meridiem == null && hour > 23) return null
        return RawHeader(a, b, c, g[1].length, hour, minute, second, meridiem, g[8])
    }

    private fun toTimestamp(h: RawHeader, order: DateOrder): Long? {
        val year: Int
        val month: Int
        val day: Int
        when (order) {
            DateOrder.DAY_FIRST -> { day = h.a; month = h.b; year = h.c }
            DateOrder.MONTH_FIRST -> { month = h.a; day = h.b; year = h.c }
            DateOrder.YEAR_FIRST -> { year = h.a; month = h.b; day = h.c }
        }
        val fullYear = if (year < 100) 2000 + year else year
        if (month !in 1..12 || day !in 1..31) return null
        val hour24 = when (h.meridiem) {
            null -> h.hour
            'a' -> h.hour % 12
            else -> h.hour % 12 + 12
        }
        return try {
            Calendar.getInstance().apply {
                isLenient = false
                clear()
                set(fullYear, month - 1, day, hour24, h.minute, h.second)
            }.timeInMillis
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Splits "Name: text". Returns null for lines without a sender (system notices). */
    private fun splitSender(rest: String): Pair<String, String>? {
        val index = rest.indexOf(": ")
        if (index > 0) {
            val name = rest.substring(0, index).trim()
            if (name.isNotEmpty() && name.length <= MAX_SENDER_LENGTH && '"' !in name && '\n' !in name) {
                return name to rest.substring(index + 2)
            }
            return null
        }
        if (rest.endsWith(":") && rest.length - 1 in 1..MAX_SENDER_LENGTH && '\n' !in rest) {
            return rest.dropLast(1).trim() to ""
        }
        // "Name:" followed by a line break (a message that starts on the next line)
        val firstBreak = rest.indexOf(":\n")
        if (firstBreak in 1..MAX_SENDER_LENGTH && '"' !in rest.substring(0, firstBreak)) {
            return rest.substring(0, firstBreak).trim() to rest.substring(firstBreak + 2)
        }
        return null
    }

    private fun classify(timestamp: Long, sender: String, raw: String): ExportMessage {
        var text = raw.trim('\n', ' ')
        var edited = false
        if (text.endsWith(EDITED_SUFFIX)) {
            text = text.removeSuffix(EDITED_SUFFIX).trimEnd('\n', ' ')
            edited = true
        }
        if (omittedLine.matches(text)) {
            val kind = when (omittedLine.matchEntire(text)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)) {
                "image", "sticker", "gif" -> ExportKind.IMAGE
                "video" -> ExportKind.VIDEO
                "audio" -> ExportKind.AUDIO
                "document", "contact card" -> ExportKind.FILE
                else -> ExportKind.IMAGE
            }
            return ExportMessage(timestamp, sender, "", kind, omitted = true, edited = edited)
        }
        if (deletedLine.matches(text)) {
            return ExportMessage(timestamp, sender, text.trimEnd('.'), deleted = true)
        }
        val attach = androidAttachment.matchEntire(text) ?: iosAttachment.matchEntire(text)
        if (attach != null) {
            val name = attach.groupValues[1].trim()
            val caption = attach.groupValues[2].trim('\n', ' ')
            return ExportMessage(timestamp, sender, caption, kindForFile(name), name, edited = edited)
        }
        return ExportMessage(timestamp, sender, text, edited = edited)
    }

    fun kindForFile(name: String): ExportKind {
        return when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "jpg", "jpeg", "png", "webp", "gif", "heic", "bmp" -> ExportKind.IMAGE
            "mp4", "3gp", "mkv", "mov", "webm", "avi" -> ExportKind.VIDEO
            "opus", "ogg", "m4a", "aac", "mp3", "amr", "wav", "caf" -> ExportKind.AUDIO
            else -> ExportKind.FILE
        }
    }

    /** Name of the other person, taken from file names like "WhatsApp Chat with Sam.txt" or "WhatsApp Chat - Sam.zip". */
    fun titleFromFileName(fileName: String?): String? {
        if (fileName.isNullOrBlank()) return null
        val base = fileName.substringAfterLast('/').trim()
        val match = Regex("^(?:WhatsApp|Whatsupp) Chat (?:with|-) (.+?)(?:\\.(?:txt|zip))?(?: \\(\\d+\\))?$", RegexOption.IGNORE_CASE)
            .find(base) ?: return null
        return match.groupValues[1].trim().ifBlank { null }
    }

    /**
     * Which participant is the person using this app. A name that matches [contactName] or [titleName] is the other side.
     * Returns null when it cannot be told (the screen then asks).
     */
    fun guessMe(participants: List<Participant>, contactName: String?, titleName: String?): String? {
        if (participants.isEmpty()) return null
        fun same(a: String, b: String?): Boolean {
            if (b.isNullOrBlank()) return false
            val x = a.trim().lowercase(Locale.ROOT)
            val y = b.trim().lowercase(Locale.ROOT)
            return x == y || x.contains(y) || y.contains(x)
        }
        val other = participants.firstOrNull { same(it.name, titleName) } ?: participants.firstOrNull { same(it.name, contactName) }
        if (other != null) {
            return participants.firstOrNull { it.name != other.name }?.name
        }
        return if (participants.size == 1) participants[0].name else null
    }
}
