package com.sirrlevi.whatsupp.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatKindsTest {
    @Test fun callCodecRoundTrips() {
        for (video in listOf(false, true)) for (result in CallResult.values()) {
            val info = CallInfo(video, result, if (result == CallResult.ANSWERED) 185 else 0)
            assertEquals(info, CallInfo.decode(info.encode()))
        }
        assertEquals(CallInfo(), CallInfo.decode(""))
        assertEquals(CallInfo(), CallInfo.decode("garbage"))
    }

    @Test fun callTitlesAndSubtitlesMatchWhatsApp() {
        assertEquals("Voice call", CallInfo(false, CallResult.ANSWERED, 185).title())
        assertEquals("3 mins", CallInfo(false, CallResult.ANSWERED, 185).subtitle())
        assertEquals("Missed video call", CallInfo(true, CallResult.MISSED).title())
        assertEquals("Tap to call back", CallInfo(true, CallResult.MISSED).subtitle())
        assertEquals("Silenced voice call", CallInfo(false, CallResult.SILENCED).title())
        assertEquals("While in \"Do Not Disturb\"", CallInfo(false, CallResult.SILENCED).subtitle())
        assertEquals("No answer", CallInfo(false, CallResult.NO_ANSWER).subtitle())
        assertEquals("Declined", CallInfo(true, CallResult.DECLINED).subtitle())
        assertEquals("Cancelled", CallInfo(true, CallResult.CANCELLED).subtitle())
    }

    @Test fun durationLabelsAndParsing() {
        assertEquals("0 secs", CallInfo.durationLabel(0))
        assertEquals("1 sec", CallInfo.durationLabel(1))
        assertEquals("45 secs", CallInfo.durationLabel(45))
        assertEquals("1 min", CallInfo.durationLabel(60))
        assertEquals("3 mins", CallInfo.durationLabel(185))
        assertEquals("1 hr", CallInfo.durationLabel(3600))
        assertEquals("1 hr 5 mins", CallInfo.durationLabel(3900))
        assertEquals("2 hrs 1 min", CallInfo.durationLabel(7260))
        assertEquals(185, CallInfo.parseDuration("3 mins"))
        assertEquals(3900, CallInfo.parseDuration("1 hr 5 mins"))
        assertEquals(45, CallInfo.parseDuration("45 secs"))
        assertEquals(125, CallInfo.parseDuration("2:05"))
        assertNull(CallInfo.parseDuration("soon"))
        assertNull(CallInfo.parseDuration(""))
    }

    @Test fun directionFixesImpossibleResults() {
        assertEquals(CallResult.NO_ANSWER, CallInfo(false, CallResult.MISSED).forDirection(outgoing = true).result)
        assertEquals(CallResult.MISSED, CallInfo(false, CallResult.NO_ANSWER).forDirection(outgoing = false).result)
        assertEquals(CallResult.ANSWERED, CallInfo(false, CallResult.ANSWERED, 5).forDirection(outgoing = true).result)
        assertTrue(CallResult.MISSED.isIncomingOnly())
        assertFalse(CallResult.DECLINED.isIncomingOnly())
    }

    @Test fun exportLabelsAreReadBackExactly() {
        val samples = listOf(
            CallInfo(false, CallResult.ANSWERED, 185),
            CallInfo(true, CallResult.ANSWERED, 3900),
            CallInfo(true, CallResult.ANSWERED, 0),
            CallInfo(false, CallResult.MISSED),
            CallInfo(true, CallResult.SILENCED),
            CallInfo(false, CallResult.NO_ANSWER),
            CallInfo(true, CallResult.DECLINED),
            CallInfo(false, CallResult.CANCELLED),
        )
        for (info in samples) assertEquals(info.exportLabel(), info, CallInfo.parseExportLabel(info.exportLabel()))
        assertEquals("Voice call (3 mins)", samples[0].exportLabel())
        assertEquals("Missed voice call", samples[3].exportLabel())
        assertNull(CallInfo.parseExportLabel("hello there"))
        assertNull(CallInfo.parseExportLabel("Voice call (whenever)"))
    }

    @Test fun voiceCodecAndClock() {
        assertEquals(VoiceInfo(42, true), VoiceInfo.decode(VoiceInfo(42, true).encode()))
        assertEquals(VoiceInfo(42, false), VoiceInfo.decode(VoiceInfo(42, false).encode()))
        assertEquals(VoiceInfo(0, true), VoiceInfo.decode(""))
        assertEquals("0:42", VoiceInfo.clock(42))
        assertEquals("1:05", VoiceInfo.clock(65))
        assertEquals("12:00", VoiceInfo.clock(720))
        assertEquals("1:02:03", VoiceInfo.clock(3723))
        assertEquals(42, VoiceInfo.parseClock("0:42"))
        assertEquals(3723, VoiceInfo.parseClock("1:02:03"))
        assertEquals(42, VoiceInfo.parseClock("42"))
        assertNull(VoiceInfo.parseClock("1:75"))
        assertNull(VoiceInfo.parseClock("a:b"))
        assertNull(VoiceInfo.parseClock("1:2:3:4"))
    }

    @Test fun noticeHelpers() {
        assertEquals(NoticeInfo.ENCRYPTION, NoticeInfo.styleOf("ENCRYPTION"))
        assertEquals(NoticeInfo.INFO, NoticeInfo.styleOf(""))
        assertEquals(NoticeInfo.ENCRYPTION_TEXT, NoticeInfo.text("", NoticeInfo.ENCRYPTION))
        assertEquals("Sam joined", NoticeInfo.text("Sam joined", NoticeInfo.INFO))
        assertEquals(NoticeInfo.ENCRYPTION_EXPORT_TEXT, NoticeInfo.exportText("", NoticeInfo.ENCRYPTION))
        assertTrue(NoticeInfo.isEncryptionSentence(NoticeInfo.ENCRYPTION_EXPORT_TEXT))
        assertFalse(NoticeInfo.isEncryptionSentence("Sam joined"))
    }

    @Test fun replyQuotesAreOneShortLine() {
        assertEquals("Photo", ReplyRefs.quoteText("", "IMAGE"))
        assertEquals("look", ReplyRefs.quoteText("look", "IMAGE"))
        assertEquals("Voice message (0:42)", ReplyRefs.quoteText("", "AUDIO", VoiceInfo(42).encode()))
        assertEquals("Voice message", ReplyRefs.quoteText("", "AUDIO", ""))
        assertEquals("Missed voice call", ReplyRefs.quoteText("", "CALL", CallInfo(false, CallResult.MISSED).encode()))
        assertEquals("a b c", ReplyRefs.quoteText("a\n  b\t c ", "TEXT"))
        assertEquals("‹b›", ReplyRefs.quoteText("<b>", "TEXT"))
        val long = ReplyRefs.quoteText("x".repeat(200), "TEXT")
        assertEquals(ReplyRefs.MAX_LENGTH, long.length)
        assertTrue(long.endsWith("…"))
        assertEquals(long, ReplyRefs.normalize(long))
        assertTrue(ReplyRefs.matchesLoosely(long, "x".repeat(200)))
        assertFalse(ReplyRefs.matchesLoosely("short", "shorter"))
    }
}
