package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.VoiceInfo
import com.sirrlevi.whatsupp.data.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Calls, voice notes, swipe replies, reactions and centred notices must survive export -> import and backup. */
class CallsAndRepliesRoundTripTest {
    private var counter = 0
    private fun options(me: String = "You", keepNotices: Boolean = true, keepOmitted: Boolean = false) =
        ImportOptions(me, "READ", keepOmitted, true, keepNotices) { "n${counter++}" }

    private val t0: Long = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 1, 21, 0, 0) }.timeInMillis

    private fun m(
        id: String, outgoing: Boolean, minute: Int, body: String = "", kind: String = "TEXT", extra: String = "",
        reply: String? = null, reactions: String = "", status: String = "READ", edited: Boolean = false,
    ) = MessageEntity(
        id = id, contactId = "c", body = body, kind = kind, outgoing = outgoing, timestamp = t0 + minute * 60_000L,
        status = status, replyToId = reply, edited = edited, reactions = reactions, extra = extra,
    )

    private val voice42 = VoiceInfo(42, true).encode()
    private val voice75Unplayed = VoiceInfo(75, false).encode()

    private val conversation = listOf(
        m("e", false, 0, kind = "NOTICE", extra = NoticeInfo.ENCRYPTION),
        m("1", false, 1, "Kal milte hain?"),
        m("2", true, 2, "Haan pakka", reply = "1", reactions = "👍|❤️"),
        m("3", true, 3, kind = "CALL", extra = CallInfo(false, CallResult.ANSWERED, 185).encode()),
        m("4", false, 4, kind = "CALL", extra = CallInfo(true, CallResult.MISSED).encode()),
        m("5", false, 5, kind = "CALL", extra = CallInfo(false, CallResult.SILENCED).encode()),
        m("6", true, 6, kind = "CALL", extra = CallInfo(true, CallResult.NO_ANSWER).encode()),
        m("7", true, 7, kind = "AUDIO", extra = voice42, status = "DELIVERED"),
        m("8", false, 8, kind = "AUDIO", extra = voice75Unplayed, reply = "7"),
        m("i", false, 9, "Sam changed their phone number: tap to message", kind = "NOTICE", extra = NoticeInfo.INFO),
        m("9", true, 10, "Line one\nline two", reply = "8", status = "SENT", edited = true),
    )

    @Test fun exportUsesReadableTags() {
        val text = ChatTextExporter.toText(conversation, "You", "Sam")
        assertTrue(text, text.contains("You: <Voice call (3 mins)> <Duration 3:05>\n"))
        assertTrue(text, text.contains("Sam: <Missed video call>\n"))
        assertTrue(text, text.contains("Sam: <Silenced voice call>\n"))
        assertTrue(text, text.contains("You: <Video call (No answer)>\n"))
        assertTrue(text, text.contains("You: <Voice message (0:42)> <Delivered>\n"))
        assertTrue(text, text.contains("Sam: <Voice message (1:15)> <In reply to You: Voice message (0:42)> <Unplayed>\n"))
        assertTrue(text, text.contains("You: Haan pakka <In reply to Sam: Kal milte hain?> <Reactions: 👍 ❤️>\n"))
        assertTrue(text, text.contains("line two <In reply to Sam: Voice message (1:15)> <Sent> <This message was edited>\n"))
        assertTrue(text, text.contains(" - Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them.\n"))
        assertTrue(text, text.contains(" - <Notice Sam changed their phone number: tap to message>\n"))
    }

    @Test fun everythingComesBackThroughTheTextExport() {
        val parsed = WhatsAppExportParser.parse(ChatTextExporter.toText(conversation, "You", "Sam"))
        assertEquals(setOf("You", "Sam"), parsed.participants.map { it.name }.toSet())
        assertEquals(9, parsed.messages.size)
        assertEquals(2, parsed.systemMessages.size)
        assertEquals(2, parsed.systemLines)

        val plan = ImportPlanner.plan(parsed, "c2", options())
        val p = plan.messages
        assertEquals(11, p.size)
        assertEquals(0, plan.unresolvedReplies)
        assertEquals(
            listOf("NOTICE", "TEXT", "TEXT", "CALL", "CALL", "CALL", "CALL", "AUDIO", "AUDIO", "NOTICE", "TEXT"),
            p.map { it.kind }
        )
        assertEquals(NoticeInfo.ENCRYPTION, p[0].extra)
        assertEquals("", p[0].body)

        assertEquals("Haan pakka", p[2].body)
        assertTrue(p[2].outgoing)
        assertEquals(p[1].id, p[2].replyToId)
        assertEquals("👍|❤️", p[2].reactions)

        assertEquals(CallInfo(false, CallResult.ANSWERED, 185).encode(), p[3].extra)
        assertTrue(p[3].outgoing)
        assertEquals(CallInfo(true, CallResult.MISSED).encode(), p[4].extra)
        assertFalse(p[4].outgoing)
        assertEquals(CallInfo(false, CallResult.SILENCED).encode(), p[5].extra)
        assertEquals(CallInfo(true, CallResult.NO_ANSWER).encode(), p[6].extra)
        assertTrue(p[6].outgoing)

        assertEquals(voice42, p[7].extra)
        assertEquals("DELIVERED", p[7].status)
        assertNull(p[7].attachmentUri)
        assertEquals(voice75Unplayed, p[8].extra)
        assertEquals(p[7].id, p[8].replyToId)
        assertFalse(p[8].outgoing)

        assertEquals(NoticeInfo.INFO, p[9].extra)
        assertEquals("Sam changed their phone number: tap to message", p[9].body)

        assertEquals("Line one\nline two", p[10].body)
        assertEquals("SENT", p[10].status)
        assertTrue(p[10].edited)
        assertEquals(p[8].id, p[10].replyToId)
        assertTrue("order is kept", p.zipWithNext().all { (a, b) -> a.timestamp < b.timestamp })
    }

    @Test fun backupKeepsExtraAndOldBackupsStillLoad() {
        val call = m("c1", false, 1, kind = "CALL", extra = CallInfo(false, CallResult.MISSED).encode())
        val note = m("v1", true, 2, kind = "AUDIO", extra = voice42, reply = "c1", reactions = "😂")
        val back = ChatBackupCodec.decode(ChatBackupCodec.encode(emptyList(), listOf(call, note), emptyMap()))
        assertEquals(listOf(call, note), back.messages)
        val old = "{\"format\":\"whatsupp-backup\",\"version\":1,\"contacts\":[],\"messages\":[" +
            "{\"id\":\"x\",\"contactId\":\"c\",\"body\":\"hi\",\"kind\":\"TEXT\",\"outgoing\":true,\"timestamp\":5}]}"
        assertEquals("", ChatBackupCodec.decode(old).messages.single().extra)
    }

    @Test fun realWhatsAppSystemLinesBecomeNoticesAndMissedCalls() {
        val text = "01/12/2026, 9:00 pm - Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them.\n" +
            "01/12/2026, 9:01 pm - Sam: hi\n" +
            "01/12/2026, 9:02 pm - Missed voice call\n" +
            "01/12/2026, 9:03 pm - Missed video call\n" +
            "01/12/2026, 9:04 pm - Sam joined using this group's invite link\n"
        val parsed = WhatsAppExportParser.parse(text)
        assertEquals(1, parsed.messages.size)
        assertEquals(4, parsed.systemLines)
        assertEquals(4, parsed.systemMessages.size)

        val kept = ImportPlanner.plan(parsed, "c", options(me = "Me")).messages
        assertEquals(listOf("NOTICE", "TEXT", "CALL", "CALL", "NOTICE"), kept.map { it.kind })
        assertEquals(NoticeInfo.ENCRYPTION, kept[0].extra)
        assertEquals(CallInfo(false, CallResult.MISSED).encode(), kept[2].extra)
        assertEquals(CallInfo(true, CallResult.MISSED).encode(), kept[3].extra)
        assertFalse(kept[2].outgoing)
        assertEquals("Sam joined using this group's invite link", kept[4].body)

        val dropped = ImportPlanner.plan(parsed, "c", options(me = "Me", keepNotices = false))
        assertEquals(listOf("hi"), dropped.messages.map { it.body })
        assertEquals(4, dropped.skippedNotices)
    }

    @Test fun voiceNotesWithFilesDurationsAndMissingFiles() {
        val text = "01/12/2026, 9:01 pm - Sam: PTT-20261201-WA0001.opus (file attached)\n" +
            "01/12/2026, 9:02 pm - Me: PTT-20261201-WA0002.opus (file attached) <Duration 0:42>\n" +
            "01/12/2026, 9:03 pm - Sam: PTT-20261201-WA0003.opus (file attached) <Unplayed>\n" +
            "01/12/2026, 9:04 pm - Sam: PTT-20261201-WA0004.opus (file attached) <Duration 1:05>\n" +
            "01/12/2026, 9:05 pm - Sam: PTT-20261201-WA0005.opus (file attached)\n"
        val parsed = WhatsAppExportParser.parse(text)
        val stored = setOf("PTT-20261201-WA0001.opus", "PTT-20261201-WA0002.opus", "PTT-20261201-WA0003.opus")
        val plan = ImportPlanner.plan(parsed, "c", options(me = "Me")) { name -> if (name in stored) "file:///x/$name" else null }
        val p = plan.messages
        // 0004 has no file but a length -> still a voice note; 0005 has neither -> dropped like any missing media
        assertEquals(4, p.size)
        assertEquals("", p[0].extra)
        assertEquals("file:///x/PTT-20261201-WA0001.opus", p[0].attachmentUri)
        assertEquals(voice42, p[1].extra)
        assertTrue(p[1].outgoing)
        assertEquals(VoiceInfo(0, false).encode(), p[2].extra)
        assertEquals(VoiceInfo(65, true).encode(), p[3].extra)
        assertNull(p[3].attachmentUri)
        assertEquals("AUDIO", p[3].kind)
        assertEquals(1, plan.skippedOmittedMedia)
    }

    @Test fun repliesFindTheRightEarlierMessage() {
        val text = "01/12/2026, 9:01 pm - Sam: ok\n" +
            "01/12/2026, 9:02 pm - Me: ok\n" +
            "01/12/2026, 9:03 pm - Sam: dinner? <In reply to Me: ok>\n" +
            "01/12/2026, 9:04 pm - Me: sure <In reply to Sam: dinner?>\n" +
            "01/12/2026, 9:05 pm - Me: lol <In reply to Sam: never said that>\n" +
            "01/12/2026, 9:06 pm - Sam: sure <In reply to Me: later message>\n" +
            "01/12/2026, 9:07 pm - Me: later message\n"
        val plan = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", options(me = "Me"))
        val p = plan.messages
        assertEquals(p[1].id, p[2].replyToId)
        assertEquals(p[2].id, p[3].replyToId)
        assertNull("quoted text that is not in the chat", p[4].replyToId)
        assertNull("a reply cannot point at a later message", p[5].replyToId)
        assertEquals(2, plan.unresolvedReplies)
        assertEquals(7, p.size)
    }

    @Test fun quotesWithBracketsAndLongTextStillMatch() {
        val long = "word ".repeat(60).trim()
        val original = listOf(
            m("1", false, 1, "a <b> c"),
            m("2", true, 2, "ok", reply = "1"),
            m("3", false, 3, long),
            m("4", true, 3, "long one", reply = "3"),
        )
        val text = ChatTextExporter.toText(original, "You", "Sam")
        assertTrue(text, text.contains("<In reply to Sam: a ‹b› c>"))
        val p = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", options()).messages
        assertEquals(4, p.size)
        assertEquals(p[0].id, p[1].replyToId)
        assertEquals(p[2].id, p[3].replyToId)
        assertEquals("a <b> c", p[0].body)
    }

    @Test fun tickTagsOnlyAppearForUnreadSentMessages() {
        val text = ChatTextExporter.toText(
            listOf(
                m("1", true, 1, "read one"),
                m("2", true, 2, "delivered one", status = "DELIVERED"),
                m("3", false, 3, "incoming"),
            ),
            "You", "Sam"
        )
        assertFalse(text, text.contains("<Seen>"))
        assertTrue(text, text.contains("delivered one <Delivered>\n"))
        val p = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", options()).messages
        assertEquals(listOf("READ", "DELIVERED", "READ"), p.map { it.status })
    }

    @Test fun tagsCanBeWrittenByHandInAnyOrder() {
        val text = "01/12/2026, 9:01 pm - Sam: hello\n" +
            "01/12/2026, 9:02 pm - Me: hi there <Reactions: 😂,👍> <Seen> <In reply to Sam: hello>\n"
        val p = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", options(me = "Me")).messages
        assertEquals("hi there", p[1].body)
        assertEquals("😂|👍", p[1].reactions)
        assertEquals(p[0].id, p[1].replyToId)
        assertEquals("READ", p[1].status)
    }

    @Test fun ordinaryAngleBracketsStayInTheMessage() {
        val p = WhatsAppExportParser.parse("01/12/2026, 9:01 pm - Sam: 5 > 3 and <b>bold</b> <3\n").messages
        assertEquals("5 > 3 and <b>bold</b> <3", p.single().body)
    }
}
