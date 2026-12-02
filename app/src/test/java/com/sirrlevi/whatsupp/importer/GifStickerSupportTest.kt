package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.chat.ReplyRefs
import com.sirrlevi.whatsupp.data.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** GIFs and stickers go through export, import, quoting and file naming like the other media kinds. */
class GifStickerSupportTest {
    private val day = "14/03/2026, 8:%02d pm - "

    @Test fun fileNamesDecideTheKind() {
        assertEquals(ExportKind.STICKER, WhatsAppExportParser.kindForFile("STK-20260314-WA0001.webp"))
        assertEquals(ExportKind.STICKER, WhatsAppExportParser.kindForFile("media/stk-20260314-wa0002.png"))
        assertEquals(ExportKind.IMAGE, WhatsAppExportParser.kindForFile("holiday.webp"))
        assertEquals(ExportKind.GIF, WhatsAppExportParser.kindForFile("anim.gif"))
        assertEquals(ExportKind.GIF, WhatsAppExportParser.kindForFile("GIF-20260314-WA0003.webp"))
        assertEquals(ExportKind.VIDEO, WhatsAppExportParser.kindForFile("STK-20260314-WA0004.mp4"))
        assertEquals(ExportKind.FILE, WhatsAppExportParser.kindForFile("plan.pdf"))
    }

    @Test fun omittedLinesKeepTheirKind() {
        val text = String.format(day, 0) + "Maya: <Sticker omitted>\n" + String.format(day, 1) + "Alex: <GIF omitted>\n" +
            String.format(day, 2) + "Maya: <Media omitted>"
        val parsed = WhatsAppExportParser.parse(text)
        assertEquals(listOf(ExportKind.STICKER, ExportKind.GIF, ExportKind.IMAGE), parsed.messages.map { it.kind })
        assertTrue(parsed.messages.all { it.omitted })
        var n = 0
        val kept = ImportPlanner.plan(parsed, "c", ImportOptions("Alex", "READ", true, true) { "k${n++}" })
        assertEquals(listOf("Sticker", "GIF", "Photo"), kept.messages.map { it.body })
        val dropped = ImportPlanner.plan(parsed, "c", ImportOptions("Alex") { "d${n++}" })
        assertEquals(3, dropped.skippedOmittedMedia)
    }

    @Test fun attachedFilesBecomeGifAndStickerMessages() {
        val text = String.format(day, 0) + "Maya: STK-20260314-WA0001.webp (file attached)\n" +
            String.format(day, 1) + "Alex: GIF-20260314-WA0001.gif (file attached)\nlol"
        var n = 0
        val plan = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", ImportOptions("Alex") { "a${n++}" }) { "file:///s/$it" }
        assertEquals(listOf("STICKER", "GIF"), plan.messages.map { it.kind })
        assertEquals(listOf("", "lol"), plan.messages.map { it.body })
        assertEquals(listOf("file:///s/STK-20260314-WA0001.webp", "file:///s/GIF-20260314-WA0001.gif"), plan.messages.map { it.attachmentUri })
    }

    @Test fun exportWritesGifAndStickerLines() {
        val t = 1_773_500_000_000L
        val list = listOf(
            MessageEntity("1", "c", "", kind = "STICKER", outgoing = false, timestamp = t),
            MessageEntity("2", "c", "caption that a sticker never has", kind = "STICKER", outgoing = false, timestamp = t + 60_000),
            MessageEntity("3", "c", "", kind = "GIF", outgoing = true, timestamp = t + 120_000),
            MessageEntity("4", "c", "", kind = "IMAGE", outgoing = true, timestamp = t + 180_000),
        )
        val omitted = ChatTextExporter.toText(list, "Alex", "Maya")
        assertTrue(omitted, omitted.contains("Maya: <Sticker omitted>\n"))
        assertTrue(omitted, omitted.contains("Alex: <GIF omitted>\n"))
        assertTrue(omitted, omitted.contains("Alex: <Media omitted>\n"))
        assertTrue(omitted, !omitted.contains("caption that a sticker never has"))
        val named = ChatTextExporter.toText(list, "Alex", "Maya") { if (it.kind == "STICKER") "STK-1.webp" else if (it.kind == "GIF") "GIF-1.gif" else null }
        assertTrue(named, named.contains("Maya: STK-1.webp (file attached)\n"))
        assertTrue(named, named.contains("Alex: GIF-1.gif (file attached)\n"))
    }

    @Test fun quotesOfGifsAndStickersMatchOnTheImportSide() {
        assertEquals("Sticker", ReplyRefs.quoteText("", "STICKER"))
        assertEquals("GIF", ReplyRefs.quoteText("", "GIF"))
        assertEquals("so true", ReplyRefs.quoteText("so true", "GIF"))
    }

    @Test fun aReplyToAStickerFindsIt() {
        val text = String.format(day, 0) + "Maya: STK-20260314-WA0001.webp (file attached)\n" +
            String.format(day, 1) + "Alex: haha <In reply to Maya: Sticker>"
        var n = 0
        val plan = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c", ImportOptions("Alex") { "r${n++}" }) { "file:///s/$it" }
        assertEquals(0, plan.unresolvedReplies)
        assertEquals(plan.messages[0].id, plan.messages[1].replyToId)
    }
}
