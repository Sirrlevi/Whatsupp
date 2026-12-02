package com.sirrlevi.whatsupp.chat

/**
 * The short one-line copy of a message that an export writes into its `<In reply to Name: ...>` tag. The importer
 * builds the same copy for every message it creates and uses it to find the message that was swiped on again, so
 * exporting and importing must always agree on it. Pure Kotlin, unit tested.
 */
object ReplyRefs {
    const val MAX_LENGTH = 80

    /** Text that stands for a message when it is quoted. */
    fun quoteText(body: String, kind: String, extra: String = ""): String {
        val raw = when (kind) {
            "IMAGE" -> body.ifBlank { "Photo" }
            "VIDEO" -> body.ifBlank { "Video" }
            "AUDIO" -> {
                val seconds = VoiceInfo.decode(extra).seconds
                if (seconds > 0) "Voice message (${VoiceInfo.clock(seconds)})" else "Voice message"
            }
            "CALL" -> CallInfo.decode(extra).title()
            "NOTICE" -> NoticeInfo.exportText(body, extra)
            "GIF" -> body.ifBlank { "GIF" }
            "STICKER" -> body.ifBlank { "Sticker" }
            "FILE" -> body.ifBlank { "Document" }
            else -> body
        }
        return normalize(raw)
    }

    /**
     * One line, no angle brackets (they would end the tag), single spaces, at most [MAX_LENGTH] characters with "…"
     * where it was cut. Normalising twice gives the same text.
     */
    fun normalize(text: String): String {
        val sb = StringBuilder(text.length.coerceAtMost(MAX_LENGTH + 8))
        var pendingSpace = false
        for (c in text) {
            when {
                c.isWhitespace() || c == '​' -> pendingSpace = sb.isNotEmpty()
                else -> {
                    if (pendingSpace) { sb.append(' '); pendingSpace = false }
                    sb.append(
                        when (c) {
                            '<' -> '‹'
                            '>' -> '›'
                            else -> c
                        }
                    )
                }
            }
            if (sb.length > MAX_LENGTH + 4) break
        }
        val flat = sb.toString().trim()
        if (flat.length <= MAX_LENGTH) return flat
        var cut = MAX_LENGTH - 1
        if (cut > 0 && Character.isHighSurrogate(flat[cut - 1])) cut--
        return flat.substring(0, cut).trimEnd() + "…"
    }

    /** True when [candidate] (already normalised) is what a quote with the text [quote] points at. */
    fun matches(quote: String, candidate: String): Boolean = quote == candidate

    /** A quote that ends with "…" was cut, so a longer message that starts the same way also matches loosely. */
    fun matchesLoosely(quote: String, candidate: String): Boolean =
        quote.endsWith("…") && quote.length > 2 && candidate.startsWith(quote.dropLast(1).trimEnd())
}
