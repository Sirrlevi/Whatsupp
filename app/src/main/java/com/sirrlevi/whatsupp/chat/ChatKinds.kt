package com.sirrlevi.whatsupp.chat

/**
 * Pure helpers for the message kinds that carry extra details (stored in `MessageEntity.extra`):
 * calls, voice notes and centred notices. No Android classes, so everything here is unit tested.
 */

enum class CallResult {
    ANSWERED, MISSED, SILENCED, NO_ANSWER, DECLINED, CANCELLED;

    /** Missed and silenced calls only exist for calls that came in. */
    fun isIncomingOnly(): Boolean = this == MISSED || this == SILENCED

    companion object {
        fun allowed(outgoing: Boolean): List<CallResult> =
            if (outgoing) listOf(ANSWERED, NO_ANSWER, DECLINED, CANCELLED)
            else listOf(ANSWERED, MISSED, SILENCED)
    }
}

data class CallInfo(
    val video: Boolean = false,
    val result: CallResult = CallResult.ANSWERED,
    val seconds: Int = 0,
) {
    fun encode(): String = "${if (video) "VIDEO" else "VOICE"}|${result.name}|${seconds.coerceAtLeast(0)}"

    private val noun: String get() = if (video) "video call" else "voice call"

    /** Bold first line of the call card. */
    fun title(): String = when (result) {
        CallResult.MISSED -> "Missed $noun"
        CallResult.SILENCED -> "Silenced $noun"
        else -> noun.replaceFirstChar { it.uppercaseChar() }
    }

    /** Second line of the call card. */
    fun subtitle(): String = when (result) {
        CallResult.ANSWERED -> durationLabel(seconds)
        CallResult.MISSED -> "Tap to call back"
        CallResult.SILENCED -> "While in \"Do Not Disturb\""
        CallResult.NO_ANSWER -> "No answer"
        CallResult.DECLINED -> "Declined"
        CallResult.CANCELLED -> "Cancelled"
    }

    /** Result forced to something that makes sense for the call direction. */
    fun forDirection(outgoing: Boolean): CallInfo =
        if (result in CallResult.allowed(outgoing)) this
        else copy(result = if (outgoing) CallResult.NO_ANSWER else CallResult.MISSED)

    /** Text used by the chat export: the title for missed/silenced calls, "Voice call (3 mins)" otherwise. */
    fun exportLabel(): String = when (result) {
        CallResult.MISSED, CallResult.SILENCED -> title()
        else -> "${title()} (${subtitle()})"
    }

    companion object {
        fun decode(extra: String): CallInfo {
            val parts = extra.split('|')
            if (parts.size < 2) return CallInfo()
            val video = parts[0].equals("VIDEO", ignoreCase = true)
            val result = CallResult.values().firstOrNull { it.name == parts[1] } ?: CallResult.ANSWERED
            val seconds = parts.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            return CallInfo(video, result, seconds)
        }

        /** "45 secs", "1 min", "3 mins", "1 hr", "1 hr 5 mins". */
        fun durationLabel(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            return when {
                s < 60 -> "$s ${if (s == 1) "sec" else "secs"}"
                s < 3600 -> {
                    val m = s / 60
                    "$m ${if (m == 1) "min" else "mins"}"
                }
                else -> {
                    val h = s / 3600
                    val m = (s % 3600) / 60
                    val hours = "$h ${if (h == 1) "hr" else "hrs"}"
                    if (m == 0) hours else "$hours $m ${if (m == 1) "min" else "mins"}"
                }
            }
        }

        private val unitPart = Regex("""(\d+)\s*(hrs?|hours?|mins?|minutes?|secs?|seconds?)""", RegexOption.IGNORE_CASE)

        /** Reads "3 mins", "1 hr 5 mins", "45 secs" or a clock like "3:05" / "1:02:03". Null when it is neither. */
        fun parseDuration(text: String): Int? {
            val t = text.trim()
            if (t.isEmpty()) return null
            VoiceInfo.parseClock(t)?.let { return it }
            val matches = unitPart.findAll(t).toList()
            if (matches.isEmpty()) return null
            var total = 0
            for (m in matches) {
                val n = m.groupValues[1].toIntOrNull() ?: return null
                total += when (m.groupValues[2].lowercase().first()) {
                    'h' -> n * 3600
                    'm' -> n * 60
                    else -> n
                }
            }
            return total
        }

        /** Reads the text produced by [exportLabel] ("Missed voice call", "Video call (No answer)", ...). */
        fun parseExportLabel(label: String): CallInfo? {
            val m = labelPattern.matchEntire(label.trim()) ?: return null
            val prefix = m.groupValues[1].lowercase().trim()
            val video = m.groupValues[2].equals("video", ignoreCase = true)
            val detail = m.groupValues[3].trim()
            val result = when {
                prefix == "missed" -> CallResult.MISSED
                prefix == "silenced" -> CallResult.SILENCED
                detail.equals("No answer", true) -> CallResult.NO_ANSWER
                detail.equals("Declined", true) -> CallResult.DECLINED
                detail.equals("Cancelled", true) -> CallResult.CANCELLED
                else -> CallResult.ANSWERED
            }
            val seconds = if (result == CallResult.ANSWERED && detail.isNotEmpty()) parseDuration(detail) ?: return null else 0
            return CallInfo(video, result, seconds)
        }

        private val labelPattern =
            Regex("""^((?:Missed |Silenced )?)(voice|video) call(?:\s*\((.*)\))?$""", RegexOption.IGNORE_CASE)
    }
}

data class VoiceInfo(val seconds: Int = 0, val played: Boolean = true) {
    fun encode(): String = "${seconds.coerceAtLeast(0)}|${if (played) 1 else 0}"

    /** "0:42" style label shown under the waveform. */
    fun clock(): String = clock(seconds)

    companion object {
        fun decode(extra: String): VoiceInfo {
            val parts = extra.split('|')
            val seconds = parts.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val played = parts.getOrNull(1)?.let { it != "0" } ?: true
            return VoiceInfo(seconds, played)
        }

        fun clock(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            val h = s / 3600
            val m = (s % 3600) / 60
            val sec = s % 60
            fun two(n: Int) = n.toString().padStart(2, '0')
            return if (h > 0) "$h:${two(m)}:${two(sec)}" else "$m:${two(sec)}"
        }

        /** "0:42", "12:05", "1:02:03" or just seconds ("42"). Null for anything else. */
        fun parseClock(text: String): Int? {
            val t = text.trim()
            if (t.isEmpty()) return null
            val parts = t.split(':')
            if (parts.size > 3 || parts.any { it.isEmpty() || !it.all(Char::isDigit) || it.length > 6 }) return null
            val nums = parts.map { it.toInt() }
            if (nums.size > 1 && nums.drop(1).any { it > 59 }) return null
            return when (nums.size) {
                1 -> nums[0]
                2 -> nums[0] * 60 + nums[1]
                else -> nums[0] * 3600 + nums[1] * 60 + nums[2]
            }
        }
    }
}

/** Centred notices in the middle of a chat. */
object NoticeInfo {
    const val ENCRYPTION = "ENCRYPTION"
    const val INFO = "INFO"

    /** What the app shows. The sentence an export file carries is [ENCRYPTION_EXPORT_TEXT]. */
    const val ENCRYPTION_TEXT =
        "Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them. Tap to learn more."
    const val ENCRYPTION_EXPORT_TEXT =
        "Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them."

    fun styleOf(extra: String): String = if (extra == ENCRYPTION) ENCRYPTION else INFO

    /** Text to display; the encryption notice may be stored with an empty body. */
    fun text(body: String, extra: String): String =
        if (styleOf(extra) == ENCRYPTION && body.isBlank()) ENCRYPTION_TEXT else body

    /** Text to write into an export. */
    fun exportText(body: String, extra: String): String =
        if (styleOf(extra) == ENCRYPTION && (body.isBlank() || body == ENCRYPTION_TEXT)) ENCRYPTION_EXPORT_TEXT else body

    fun isEncryptionSentence(text: String): Boolean =
        text.trim().startsWith("Messages and calls are end-to-end encrypted", ignoreCase = true)
}
