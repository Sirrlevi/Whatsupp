package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportPlannerTest {
    private var counter = 0
    private fun options(me: String = "Me", keepOmitted: Boolean = false, status: String = "READ") =
        ImportOptions(me, status, keepOmitted, true) { "id${counter++}" }

    private val text = "5/3/2024, 9:41 pm - Sam: hi\n" +
        "5/3/2024, 9:41 pm - Me: hello\n" +
        "5/3/2024, 9:41 pm - Sam: <Media omitted>\n" +
        "5/3/2024, 9:42 pm - Me: IMG-1.jpg (file attached)\ncaption\n" +
        "5/3/2024, 9:43 pm - Sam: You deleted this message"

    @Test fun sidesStatusAndOrder() {
        val plan = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c1", options(status = "DELIVERED"))
        val m = plan.messages
        assertEquals(listOf("hi", "hello", "This message was deleted"), m.map { it.body })
        assertFalse(m[0].outgoing)
        assertTrue(m[1].outgoing)
        assertEquals("DELIVERED", m[1].status)
        assertEquals("READ", m[0].status)
        assertTrue("timestamps strictly increase even inside one minute", m.zipWithNext().all { (a, b) -> a.timestamp < b.timestamp })
        assertEquals(2, plan.skippedOmittedMedia)
    }

    @Test fun attachmentsAreLinkedWhenTheFileIsThere() {
        val plan = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c1", options()) { name ->
            if (name == "IMG-1.jpg") "file:///stored/IMG-1.jpg" else null
        }
        val image = plan.messages.first { it.kind == "IMAGE" }
        assertEquals("file:///stored/IMG-1.jpg", image.attachmentUri)
        assertEquals("caption", image.body)
        assertTrue(image.outgoing)
        assertEquals(1, plan.attachedMedia)
    }

    @Test fun missingFilesAreDroppedUnlessKept() {
        val dropped = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c1", options())
        assertTrue(dropped.messages.none { it.kind == "IMAGE" })
        val kept = ImportPlanner.plan(WhatsAppExportParser.parse(text), "c1", options(keepOmitted = true))
        assertEquals(listOf("Photo", "caption"), kept.messages.filter { it.body == "Photo" || it.body == "caption" }.map { it.body })
    }

    @Test fun groupMessagesGetTheSenderName() {
        val group = "5/3/2024, 9:41 pm - Sam: hi\n5/3/2024, 9:42 pm - Kim: yo\n5/3/2024, 9:43 pm - Me: hey"
        val plan = ImportPlanner.plan(WhatsAppExportParser.parse(group), "c1", options())
        assertEquals(listOf("Sam: hi", "Kim: yo", "hey"), plan.messages.map { it.body })
    }

    @Test fun exportThenImportKeepsTheConversation() {
        val original = listOf(
            MessageEntity("1", "c", "Hello\nsecond line", outgoing = true, timestamp = 1_700_000_000_000L),
            MessageEntity("2", "c", "Reply: with colon", outgoing = false, timestamp = 1_700_000_060_000L, edited = true),
            MessageEntity("3", "c", "", kind = "IMAGE", outgoing = false, timestamp = 1_700_000_120_000L),
        )
        val txt = ChatTextExporter.toText(original, "You", "Sam")
        val parsed = WhatsAppExportParser.parse(txt)
        assertEquals(setOf("You", "Sam"), parsed.participants.map { it.name }.toSet())
        val plan = ImportPlanner.plan(parsed, "c2", options(me = "You"))
        assertEquals(listOf("Hello\nsecond line", "Reply: with colon"), plan.messages.map { it.body })
        assertTrue(plan.messages[0].outgoing)
        assertTrue(plan.messages[1].edited)
        assertEquals(original[0].timestamp / 60_000, plan.messages[0].timestamp / 60_000)
        assertEquals(1, plan.skippedOmittedMedia)
    }

    @Test fun exportFileNameIsReadableAgain() {
        val name = ChatTextExporter.fileName("Sam/Taylor", "txt")
        assertEquals("Whatsupp Chat with Sam_Taylor.txt", name)
        assertEquals("Sam_Taylor", WhatsAppExportParser.titleFromFileName(name))
    }

    @Test fun backupKeepsEverything() {
        val contact = ContactEntity("c", "Sam", "+1 555", "content://avatar/1", "Busy", 5L, true, false, false, true, true, true)
        val message = MessageEntity("m", "c", "hi", "IMAGE", "content://x/1", true, 99L, "DELIVERED", "r", true, "❤️|😂", false)
        val json = ChatBackupCodec.encode(listOf(contact), listOf(message), mapOf("m:m" to "media/m.jpg", "a:c" to "avatars/c.jpg"))
        val back = ChatBackupCodec.decode(json)
        assertEquals(listOf(contact), back.contacts)
        assertEquals(listOf(message), back.messages)
        assertEquals("media/m.jpg", back.entries["m:m"])
        assertEquals("avatars/c.jpg", back.entries["a:c"])
    }

    @Test fun largeExportsAreNotTruncatedByMessageCount() {
        val export = (0 until 10_000).joinToString("\n") { index ->
            "5/3/2024, 9:41 pm - Sam: message $index"
        }
        val parsed = WhatsAppExportParser.parse(export)
        val plan = ImportPlanner.plan(parsed, "c1", options())
        assertEquals(10_000, parsed.messages.size)
        assertEquals(10_000, plan.messages.size)
    }
    @Test(expected = IllegalArgumentException::class) fun backupRejectsOtherFiles() {
        ChatBackupCodec.decode("{\"hello\":1}")
    }
}
