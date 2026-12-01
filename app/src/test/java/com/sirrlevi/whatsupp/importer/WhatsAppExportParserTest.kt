package com.sirrlevi.whatsupp.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WhatsAppExportParserTest {
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(y, mo - 1, d, h, mi, s) }.timeInMillis

    @Test fun androidTwelveHourWithNarrowNoBreakSpace() {
        val text = "31/12/2023, 9:41 pm - Sam: Hello there\n" +
            "31/12/2023, 9:42 pm - Alex: Hi!\n" +
            "1/1/2024, 12:05 am - Sam: Happy new year"
        val p = WhatsAppExportParser.parse(text)
        assertEquals(3, p.messages.size)
        assertEquals(at(2023, 12, 31, 21, 41), p.messages[0].timestamp)
        assertEquals("Sam", p.messages[0].sender)
        assertEquals("Hello there", p.messages[0].body)
        assertEquals(at(2024, 1, 1, 0, 5), p.messages[2].timestamp)
        assertEquals(DateOrder.DAY_FIRST, p.dateOrder)
        assertFalse(p.dateOrderAmbiguous)
    }

    @Test fun twelveOclockHandling() {
        val p = WhatsAppExportParser.parse("5/3/2024, 12:30 pm - A: noon\n5/3/2024, 12:30 am - A: midnight")
        assertEquals(at(2024, 3, 5, 12, 30), p.messages[0].timestamp)
        assertEquals(at(2024, 3, 5, 0, 30), p.messages[1].timestamp)
    }

    @Test fun twentyFourHourClock() {
        val p = WhatsAppExportParser.parse("12/11/23, 21:41 - Sam: late\n13/11/23, 07:05 - Alex: early")
        assertEquals(at(2023, 11, 12, 21, 41), p.messages[0].timestamp)
        assertEquals(at(2023, 11, 13, 7, 5), p.messages[1].timestamp)
    }

    @Test fun monthFirstIsDetectedFromADayAbove12() {
        val p = WhatsAppExportParser.parse("12/31/23, 9:41 PM - Sam: a\n1/2/24, 8:00 AM - Alex: b")
        assertEquals(DateOrder.MONTH_FIRST, p.dateOrder)
        assertEquals(at(2023, 12, 31, 21, 41), p.messages[0].timestamp)
        assertEquals(at(2024, 1, 2, 8, 0), p.messages[1].timestamp)
    }

    @Test fun ambiguousDatesAreFlaggedAndCanBeForced() {
        val text = "01/02/2024, 9:00 am - Sam: x"
        val p = WhatsAppExportParser.parse(text)
        assertTrue(p.dateOrderAmbiguous)
        assertEquals(at(2024, 2, 1, 9, 0), p.messages[0].timestamp)
        val forced = WhatsAppExportParser.parse(text, DateOrder.MONTH_FIRST)
        assertEquals(at(2024, 1, 2, 9, 0), forced.messages[0].timestamp)
    }

    @Test fun yearFirstDates() {
        val p = WhatsAppExportParser.parse("2023-12-31, 21:41:05 - Sam: hi")
        assertEquals(DateOrder.YEAR_FIRST, p.dateOrder)
        assertEquals(at(2023, 12, 31, 21, 41, 5), p.messages[0].timestamp)
    }

    @Test fun iosBracketsWithDirectionMarksAndSeconds() {
        val text = "‎[31/12/23, 9:41:05 PM] Sam: ‎<attached: 00000012-PHOTO-2023-12-31-21-41-05.jpg>\n" +
            "[31/12/23, 9:42:10 PM] Alex: Nice one\n" +
            "‎[31/12/23, 9:43:00 PM] Sam: ‎image omitted"
        val p = WhatsAppExportParser.parse(text)
        assertEquals(3, p.messages.size)
        assertEquals(at(2023, 12, 31, 21, 41, 5), p.messages[0].timestamp)
        assertEquals(ExportKind.IMAGE, p.messages[0].kind)
        assertEquals("00000012-PHOTO-2023-12-31-21-41-05.jpg", p.messages[0].attachmentName)
        assertTrue(p.messages[2].omitted)
        assertEquals(ExportKind.IMAGE, p.messages[2].kind)
    }

    @Test fun multiLineMessagesAndSystemLines() {
        val text = "31/12/2023, 9:41 pm - Messages and calls are end-to-end encrypted. No one outside of this chat can read them.\n" +
            "31/12/2023, 9:41 pm - Sam: first line\nsecond line\n\nfourth line\n" +
            "31/12/2023, 9:43 pm - Alex: ok\n" +
            "31/12/2023, 9:44 pm - Sam changed the group description\n"
        val p = WhatsAppExportParser.parse(text)
        assertEquals(2, p.messages.size)
        assertEquals("first line\nsecond line\n\nfourth line", p.messages[0].body)
        assertEquals(2, p.systemLines)
    }

    @Test fun colonsInsideTheMessageStayInTheMessage() {
        val p = WhatsAppExportParser.parse("31/12/2023, 9:41 pm - Sam: note: call me at 5: ok")
        assertEquals("Sam", p.messages[0].sender)
        assertEquals("note: call me at 5: ok", p.messages[0].body)
    }

    @Test fun mediaDeletedAndEditedLines() {
        val text = "31/12/2023, 9:41 pm - Sam: <Media omitted>\n" +
            "31/12/2023, 9:42 pm - Alex: IMG-20231231-WA0001.jpg (file attached)\nlook at this\n" +
            "31/12/2023, 9:43 pm - Alex: VID-20231231-WA0002.mp4 (file attached)\n" +
            "31/12/2023, 9:44 pm - Sam: PTT-20231231-WA0003.opus (file attached)\n" +
            "31/12/2023, 9:45 pm - Sam: report.pdf (file attached)\n" +
            "31/12/2023, 9:46 pm - Sam: You deleted this message\n" +
            "31/12/2023, 9:47 pm - Alex: This message was deleted\n" +
            "31/12/2023, 9:48 pm - Sam: fixed text <This message was edited>"
        val m = WhatsAppExportParser.parse(text).messages
        assertTrue(m[0].omitted)
        assertEquals(ExportKind.IMAGE, m[1].kind)
        assertEquals("IMG-20231231-WA0001.jpg", m[1].attachmentName)
        assertEquals("look at this", m[1].body)
        assertEquals(ExportKind.VIDEO, m[2].kind)
        assertEquals(ExportKind.AUDIO, m[3].kind)
        assertEquals(ExportKind.FILE, m[4].kind)
        assertTrue(m[5].deleted)
        assertTrue(m[6].deleted)
        assertTrue(m[7].edited)
        assertEquals("fixed text", m[7].body)
    }

    @Test fun participantsAreSortedByActivity() {
        val p = WhatsAppExportParser.parse("1/1/2024, 1:00 pm - A: x\n1/1/2024, 1:01 pm - B: x\n1/1/2024, 1:02 pm - B: y")
        assertEquals(listOf("B", "A"), p.participants.map { it.name })
    }

    @Test fun titleFromFileName() {
        assertEquals("Sam Taylor", WhatsAppExportParser.titleFromFileName("WhatsApp Chat with Sam Taylor.txt"))
        assertEquals("Sam", WhatsAppExportParser.titleFromFileName("WhatsApp Chat - Sam.zip"))
        assertEquals("Sam", WhatsAppExportParser.titleFromFileName("Whatsupp Chat with Sam (2).txt"))
        assertNull(WhatsAppExportParser.titleFromFileName("notes.txt"))
        assertNull(WhatsAppExportParser.titleFromFileName(null))
    }

    @Test fun guessingWhoIsMe() {
        val people = listOf(Participant("Sam Taylor", 10), Participant("Me", 8))
        assertEquals("Me", WhatsAppExportParser.guessMe(people, null, "Sam Taylor"))
        assertEquals("Me", WhatsAppExportParser.guessMe(people, "sam", null))
        assertNull(WhatsAppExportParser.guessMe(people, null, null))
        assertEquals("Solo", WhatsAppExportParser.guessMe(listOf(Participant("Solo", 3)), null, null))
    }
}
