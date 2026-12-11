package com.sirrlevi.whatsupp

import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.VoiceInfo
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.ui.ChatFormatting
import com.sirrlevi.whatsupp.ui.WaChatItem
import com.sirrlevi.whatsupp.ui.buildChatItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ChatMappingTest {
    private fun at(day: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, day, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun msg(
        id: String, outgoing: Boolean, t: Long, body: String = id, reply: String? = null, deleted: Boolean = false,
        kind: String = "TEXT"
    ) = MessageEntity(id = id, contactId = "c", body = body, kind = kind, outgoing = outgoing, timestamp = t, replyToId = reply, isDeleted = deleted)

    private fun bubbles(items: List<WaChatItem>) = items.filterIsInstance<WaChatItem.Msg>().map { it.bubble }

    @Test fun dayChipComesBeforeFirstMessageOfEachDay() {
        val items = buildChatItems(
            listOf(msg("a", false, at(18, 9, 0)), msg("b", true, at(18, 9, 5)), msg("c", true, at(19, 8, 0))),
            "Sam"
        )
        assertEquals(listOf("day", "msg", "msg", "day", "msg"), items.map { if (it is WaChatItem.Day) "day" else "msg" })
    }

    @Test fun tailAndGapFollowSenderRuns() {
        val b = bubbles(
            buildChatItems(
                listOf(msg("a", true, at(18, 9, 0)), msg("b", true, at(18, 9, 1)), msg("c", false, at(18, 9, 2))),
                "Sam"
            )
        )
        assertTrue(b[0].tail)
        assertFalse(b[1].tail)
        assertEquals(8f, b[1].gapAbove, 0f)
        assertTrue(b[2].tail)
        assertEquals(30f, b[2].gapAbove, 0f)
    }

    @Test fun nextRunAfterLoneEmojiStartsCloserToItsPill() {
        val b = bubbles(
            buildChatItems(
                listOf(
                    msg("a", true, at(18, 9, 0), body = "\uD83D\uDE22"),
                    msg("b", false, at(18, 9, 1)),
                    msg("c", false, at(18, 9, 2)),
                    msg("d", true, at(18, 9, 3), body = "\uD83D\uDE22"),
                    msg("e", true, at(18, 9, 4)),
                    msg("f", false, at(18, 9, 5))
                ),
                "Sam"
            )
        )
        // a lone emoji row ends in its time pill: the other side starts 23.45 px under it, the same side as usual
        assertEquals(23.45f, b[1].gapAbove, 0f)
        assertEquals(8f, b[2].gapAbove, 0f)
        assertEquals(8f, b[4].gapAbove, 0f)
        assertEquals(30f, b[5].gapAbove, 0f)
    }

    @Test fun photosAndStickersOnTheWallpaperHaveTheirOwnGaps() {
        val b = bubbles(
            buildChatItems(
                listOf(
                    msg("a", false, at(18, 9, 0)),
                    msg("b", false, at(18, 9, 1), kind = "IMAGE", body = ""),
                    msg("c", true, at(18, 9, 2)),
                    msg("d", true, at(18, 9, 3), kind = "STICKER", body = ""),
                    msg("e", false, at(18, 9, 4)),
                    msg("f", false, at(18, 9, 5), kind = "IMAGE", body = "caption")
                ),
                "Sam"
            )
        )
        // a photo starts 37.6 px under the row above, a sticker 26.2 px; the next run starts 23.45 px under their pill
        assertEquals(37.6f, b[1].gapAbove, 0f)
        assertEquals(23.45f, b[2].gapAbove, 0f)
        assertEquals(26.2f, b[3].gapAbove, 0f)
        assertEquals(23.45f, b[4].gapAbove, 0f)
        // a photo with a caption sits in a bubble like any message
        assertEquals(8f, b[5].gapAbove, 0f)
    }

    @Test fun newDayStartsNewRunEvenForSameSender() {
        val b = bubbles(buildChatItems(listOf(msg("a", true, at(18, 23, 59)), msg("b", true, at(19, 0, 1))), "Sam"))
        assertTrue(b[1].tail)
        // the first bubble under a date chip sits further below it than a normal new run
        assertEquals(42f, b[1].gapAbove, 0f)
    }

    @Test fun deletedMessagesAreSkippedAndDoNotBreakRuns() {
        val b = bubbles(
            buildChatItems(
                listOf(msg("a", true, at(18, 9, 0)), msg("x", false, at(18, 9, 1), deleted = true), msg("b", true, at(18, 9, 2))),
                "Sam"
            )
        )
        assertEquals(listOf("a", "b"), b.map { it.id })
        assertFalse(b[1].tail)
    }

    @Test fun replyBecomesQuoteWithSenderName() {
        val b = bubbles(
            buildChatItems(
                listOf(msg("a", false, at(18, 9, 0), "Where are you?"), msg("b", true, at(18, 9, 1), "Home", reply = "a")),
                "Sam"
            )
        )
        assertNull(b[0].quote)
        val quote = b[1].quote
        assertNotNull(quote)
        assertEquals("Sam", quote!!.title)
        assertFalse(quote.fromMe)
        assertEquals("Where are you?", quote.text)
    }

    @Test fun bubbleTimeIsUpperCaseTwelveHour() {
        assertEquals("6:42 PM", ChatFormatting.bubbleTime(at(18, 18, 42)))
        assertEquals("9:05 AM", ChatFormatting.bubbleTime(at(18, 9, 5)))
    }

    @Test fun quotePreviewNamesMedia() {
        assertEquals("Photo", ChatFormatting.quotePreview("", "IMAGE"))
        assertEquals("Voice message", ChatFormatting.quotePreview("", "AUDIO"))
        assertEquals("Document", ChatFormatting.quotePreview("", "FILE"))
    }

    @Test fun dayChipSaysTodayAndYesterday() {
        val now = at(20, 15, 0)
        assertEquals("Today", ChatFormatting.dayChip(at(20, 0, 5), now))
        assertEquals("Today", ChatFormatting.dayChip(at(20, 23, 59), now))
        assertEquals("Yesterday", ChatFormatting.dayChip(at(19, 23, 59), now))
        assertEquals(ChatFormatting.dateLabel(at(17, 12, 0)), ChatFormatting.dayChip(at(17, 12, 0), now))
    }

    @Test fun chipsUseRelativeLabels() {
        val now = at(20, 15, 0)
        val items = buildChatItems(listOf(msg("a", false, at(19, 9, 0)), msg("b", true, at(20, 9, 0))), "Sam", now)
        assertEquals(listOf("Yesterday", "Today"), items.filterIsInstance<WaChatItem.Day>().map { it.label })
    }

    @Test fun listTimeFollowsTheChatListRules() {
        val now = at(20, 15, 0)
        assertEquals("9:05 AM", ChatFormatting.listTime(at(20, 9, 5), now))
        assertEquals("Yesterday", ChatFormatting.listTime(at(19, 22, 0), now))
        assertEquals(java.text.SimpleDateFormat("EEEE", java.util.Locale.ENGLISH).format(java.util.Date(at(16, 10, 0))), ChatFormatting.listTime(at(16, 10, 0), now))
        assertEquals("01/11/26", ChatFormatting.listTime(at(1, 10, 0), now))
    }

    private fun special(id: String, outgoing: Boolean, t: Long, kind: String, extra: String = "", body: String = "", reply: String? = null) =
        MessageEntity(id = id, contactId = "c", body = body, kind = kind, outgoing = outgoing, timestamp = t, replyToId = reply, extra = extra)

    @Test fun encryptionNoticeIsACentredRowAndStartsANewRun() {
        val items = buildChatItems(
            listOf(special("n", false, at(18, 9, 0), "NOTICE", NoticeInfo.ENCRYPTION), msg("a", false, at(18, 9, 1))),
            "Sam"
        )
        assertEquals(listOf("day", "notice", "msg"), items.map { if (it is WaChatItem.Day) "day" else if (it is WaChatItem.Notice) "notice" else "msg" })
        val notice = items.filterIsInstance<WaChatItem.Notice>().single()
        assertEquals(NoticeInfo.ENCRYPTION_TEXT, notice.text)
        assertEquals(NoticeInfo.ENCRYPTION, notice.style)
        assertTrue(bubbles(items).single().tail)
    }

    @Test fun callCardsKeepTheirOwnTailAndBreakRuns() {
        val call = CallInfo(false, CallResult.ANSWERED, 185).encode()
        val b = bubbles(
            buildChatItems(
                listOf(
                    msg("a", true, at(18, 9, 0)),
                    special("c", true, at(18, 9, 1), "CALL", call),
                    msg("b", true, at(18, 9, 2)),
                ),
                "Sam"
            )
        )
        assertEquals(listOf(true, true, true), b.map { it.tail })
        assertEquals("CALL", b[1].kind)
        assertEquals(call, b[1].extra)
    }

    @Test fun repliesToVoiceNotesAndCallsQuoteALabel() {
        val voice = VoiceInfo(42, true).encode()
        val missed = CallInfo(false, CallResult.MISSED).encode()
        val b = bubbles(
            buildChatItems(
                listOf(
                    special("v", true, at(18, 9, 0), "AUDIO", voice),
                    special("c", false, at(18, 9, 1), "CALL", missed),
                    msg("r1", false, at(18, 9, 2), "nice", reply = "v"),
                    msg("r2", true, at(18, 9, 3), "sorry", reply = "c"),
                ),
                "Sam"
            )
        )
        assertEquals("Voice message (0:42)", b[2].quote!!.text)
        assertTrue(b[2].quote!!.fromMe)
        assertEquals("You", b[2].quote!!.title)
        assertEquals("Missed voice call", b[3].quote!!.text)
        assertFalse(b[3].quote!!.fromMe)
        assertEquals("Sam", b[3].quote!!.title)
    }

    @Test fun previewsForCallsVoiceNotesAndNotices() {
        assertEquals("Voice call", ChatFormatting.preview("", "CALL", CallInfo(false, CallResult.ANSWERED, 10).encode()))
        assertEquals("Missed video call", ChatFormatting.preview("", "CALL", CallInfo(true, CallResult.MISSED).encode()))
        assertEquals("Voice message (0:42)", ChatFormatting.preview("", "AUDIO", "42|1"))
        assertEquals("Voice message (0:42)", ChatFormatting.quotePreview("", "AUDIO", "42|1"))
        assertEquals("Sam joined", ChatFormatting.preview("Sam joined", "NOTICE", NoticeInfo.INFO))
        assertTrue(ChatFormatting.preview("", "NOTICE", NoticeInfo.ENCRYPTION).startsWith("Messages and calls are end-to-end"))
    }
}
