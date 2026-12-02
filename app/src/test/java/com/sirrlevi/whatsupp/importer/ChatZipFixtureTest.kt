package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.VoiceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `fixtures/example_chat.txt` is what `tools/build_chat_zip.py` writes for `tools/example/example_chat.json`: a chat with
 * every kind of event. One import of it has to bring everything back, which is what this test pins down.
 */
class ChatZipFixtureTest {
    private val text: String = requireNotNull(javaClass.classLoader!!.getResourceAsStream("fixtures/example_chat.txt")) {
        "fixtures/example_chat.txt is missing from the test resources"
    }.use { it.readBytes().toString(Charsets.UTF_8) }

    private val mediaNames = setOf(
        "IMG-20260314-WA0001.jpg", "PTT-20260314-WA0001.opus", "STK-20260314-WA0001.webp",
        "GIF-20260314-WA0001.gif", "VID-20260314-WA0001.mp4", "plan.pdf",
    )

    private fun plan(present: Set<String> = mediaNames): ImportPlan {
        var counter = 0
        return ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", ImportOptions("Alex") { "id${counter++}" }) { name ->
            if (name in present) "file:///stored/$name" else null
        }
    }

    @Test fun theFileIsReadAsDayFirstWithTwoPeople() {
        val parsed = WhatsAppExportParser.parse(text)
        assertEquals(DateOrder.DAY_FIRST, parsed.dateOrder)
        assertFalse(parsed.dateOrderAmbiguous)
        assertEquals(setOf("Alex", "Maya"), parsed.participants.map { it.name }.toSet())
        assertEquals(2, parsed.systemMessages.size)
    }

    @Test fun everyEventKindArrivesInOrder() {
        val plan = plan()
        assertEquals(0, plan.skippedOmittedMedia)
        assertEquals(0, plan.skippedEmpty)
        assertEquals(0, plan.unresolvedReplies)
        assertEquals(6, plan.attachedMedia)
        assertEquals(
            listOf(
                "NOTICE", "TEXT", "TEXT", "TEXT", "TEXT", "IMAGE", "TEXT", "AUDIO", "AUDIO", "TEXT",
                "CALL", "CALL", "CALL", "CALL", "CALL", "CALL", "CALL",
                "STICKER", "GIF", "VIDEO", "FILE", "NOTICE", "TEXT", "TEXT",
            ),
            plan.messages.map { it.kind },
        )
        assertTrue(plan.messages.zipWithNext().all { (a, b) -> a.timestamp < b.timestamp })
    }

    @Test fun textsSidesAndTicks() {
        val m = plan().messages
        assertFalse(m[1].outgoing)
        assertTrue(m[2].outgoing)
        assertEquals("kal ka plan final karna tha\nand ek photo bhi dekh", m[4].body)
        assertEquals("kya hua 😄", m[3].body)
        assertEquals("READ", m[2].status)
        assertEquals("SENT", m[23].status)
        assertTrue(m[9].edited)
        assertEquals("This message was deleted", m[22].body)
        assertFalse(m[22].outgoing)
    }

    @Test fun repliesPointAtTheRightMessages() {
        val m = plan().messages
        assertEquals(m[1].id, m[2].replyToId)
        assertEquals(m[5].id, m[6].replyToId)
        assertEquals(m[7].id, m[9].replyToId)
        assertNull(m[1].replyToId)
    }

    @Test fun reactionsSurvive() {
        val m = plan().messages
        assertEquals("👍", m[4].reactions)
        assertEquals("😍|🔥", m[6].reactions)
    }

    @Test fun voiceNotesKeepLengthAndPlayedState() {
        val m = plan().messages
        assertEquals(VoiceInfo(7, false), VoiceInfo.decode(m[7].extra))
        assertEquals("file:///stored/PTT-20260314-WA0001.opus", m[7].attachmentUri)
        assertFalse(m[7].outgoing)
        assertEquals(VoiceInfo(23, true), VoiceInfo.decode(m[8].extra))
        assertNull("a voice note without a file is only a length", m[8].attachmentUri)
        assertTrue(m[8].outgoing)
    }

    @Test fun callsKeepDirectionResultAndExactLength() {
        val m = plan().messages
        assertEquals(CallInfo(false, CallResult.ANSWERED, 185), CallInfo.decode(m[10].extra))
        assertEquals(CallInfo(true, CallResult.MISSED), CallInfo.decode(m[11].extra))
        assertEquals(CallInfo(false, CallResult.SILENCED), CallInfo.decode(m[12].extra))
        assertEquals(CallInfo(false, CallResult.NO_ANSWER), CallInfo.decode(m[13].extra))
        assertEquals(CallInfo(true, CallResult.DECLINED), CallInfo.decode(m[14].extra))
        assertEquals(CallInfo(false, CallResult.CANCELLED), CallInfo.decode(m[15].extra))
        assertEquals(CallInfo(true, CallResult.ANSWERED, 3725), CallInfo.decode(m[16].extra))
        assertFalse(m[10].outgoing)
        assertTrue(m[13].outgoing)
    }

    @Test fun mediaKindsKeepTheirFilesAndCaptions() {
        val m = plan().messages
        assertEquals("yahan chalein?", m[5].body)
        assertEquals("file:///stored/IMG-20260314-WA0001.jpg", m[5].attachmentUri)
        assertEquals("", m[17].body)
        assertEquals("file:///stored/STK-20260314-WA0001.webp", m[17].attachmentUri)
        assertEquals("", m[18].body)
        assertEquals("file:///stored/GIF-20260314-WA0001.gif", m[18].attachmentUri)
        assertEquals("ye dekh", m[19].body)
        assertEquals("file:///stored/VID-20260314-WA0001.mp4", m[19].attachmentUri)
        assertEquals("plan.pdf", m[20].body)
        assertEquals("file:///stored/plan.pdf", m[20].attachmentUri)
    }

    @Test fun noticesArrive() {
        val m = plan().messages
        assertEquals(NoticeInfo.ENCRYPTION, m[0].extra)
        assertEquals(NoticeInfo.INFO, m[21].extra)
        assertEquals("Maya changed their phone number to a new number", m[21].body)
    }

    @Test fun summaryCountsEverything() {
        val summary = ExportSummary.of(WhatsAppExportParser.parse(text), mediaNames, isZip = true)
        assertEquals(7, summary.messages)
        assertEquals(2, summary.voiceNotes)
        assertEquals(7, summary.calls)
        assertEquals(2, summary.missedCalls)
        assertEquals(1, summary.photos)
        assertEquals(1, summary.videos)
        assertEquals(1, summary.gifs)
        assertEquals(1, summary.stickers)
        assertEquals(1, summary.files)
        assertEquals(3, summary.replies)
        assertEquals(2, summary.reactions)
        assertEquals(2, summary.notices)
        assertTrue(summary.missingMedia.isEmpty())
        assertEquals("", summary.describeMissing())
        assertEquals(
            "7 messages · 2 voice notes · 7 calls (2 missed) · 1 photo · 1 video · 1 GIF · 1 sticker · 1 file · 3 replies · 2 reactions · 2 notices",
            summary.describe(),
        )
    }

    @Test fun missingFilesAreReported() {
        val parsed = WhatsAppExportParser.parse(text)
        val withoutSticker = ExportSummary.of(parsed, mediaNames - "STK-20260314-WA0001.webp", isZip = true)
        assertEquals(listOf("STK-20260314-WA0001.webp"), withoutSticker.missingMedia)
        assertTrue(withoutSticker.describeMissing().contains("STK-20260314-WA0001.webp"))
        val plainText = ExportSummary.of(parsed, emptySet(), isZip = false)
        assertEquals(6, plainText.missingMedia.size)
        assertNotNull(plainText.describeMissing().takeIf { it.isNotEmpty() })
    }

    @Test fun aMissingStickerFileIsDroppedNotInvented() {
        val plan = plan(present = mediaNames - "STK-20260314-WA0001.webp")
        assertEquals(23, plan.messages.size)
        assertEquals(1, plan.skippedOmittedMedia)
        assertTrue(plan.messages.none { it.kind == "STICKER" })
    }
}
