package com.sirrlevi.whatsupp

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

    private fun msg(id: String, outgoing: Boolean, t: Long, body: String = id, reply: String? = null, deleted: Boolean = false) =
        MessageEntity(id = id, contactId = "c", body = body, outgoing = outgoing, timestamp = t, replyToId = reply, isDeleted = deleted)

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
        assertEquals(4f, b[1].gapAbove, 0f)
        assertTrue(b[2].tail)
        assertEquals(27.5f, b[2].gapAbove, 0f)
    }

    @Test fun newDayStartsNewRunEvenForSameSender() {
        val b = bubbles(buildChatItems(listOf(msg("a", true, at(18, 23, 59)), msg("b", true, at(19, 0, 1))), "Sam"))
        assertTrue(b[1].tail)
        assertEquals(27.5f, b[1].gapAbove, 0f)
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
}
