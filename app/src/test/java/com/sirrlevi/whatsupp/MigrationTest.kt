package com.sirrlevi.whatsupp

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Opens a database written by the previous release (version 3, no `extra` column) with the real migrations, to prove
 * that adding calls and voice-note lengths cannot lose or change anyone's existing chats.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private fun createVersion3(context: Context, name: String) {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `contacts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, " +
                    "`avatarUri` TEXT, `about` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isPinned` INTEGER NOT NULL, " +
                    "`notificationsEnabled` INTEGER NOT NULL, `mediaVisibility` INTEGER NOT NULL, " +
                    "`disappearingMessages` INTEGER NOT NULL, `chatLocked` INTEGER NOT NULL, " +
                    "`isArchived` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `messages` (`id` TEXT NOT NULL, `contactId` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, `attachmentUri` TEXT, `outgoing` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, " +
                    "`status` TEXT NOT NULL, `replyToId` TEXT, `edited` INTEGER NOT NULL, `reactions` TEXT NOT NULL, " +
                    "`isDeleted` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                    "FOREIGN KEY(`contactId`) REFERENCES `contacts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_contactId` ON `messages` (`contactId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_timestamp` ON `messages` (`timestamp`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `import_history` (`id` TEXT NOT NULL, `contactId` TEXT NOT NULL, " +
                    "`sourceName` TEXT NOT NULL, `replaceExisting` INTEGER NOT NULL, `previousMessagesJson` TEXT NOT NULL, " +
                    "`importedMessagesJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `undone` INTEGER NOT NULL DEFAULT 0, " +
                    "PRIMARY KEY(`id`), FOREIGN KEY(`contactId`) REFERENCES `contacts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_import_history_contactId` ON `import_history` (`contactId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_import_history_createdAt` ON `import_history` (`createdAt`)")
            db.execSQL(
                "INSERT INTO contacts VALUES ('c1', 'Sam', '+91 99999 00000', NULL, 'Busy', 1000, 1, 1, 1, 0, 0, 0)"
            )
            db.execSQL("INSERT INTO messages VALUES ('m1', 'c1', 'Hello', 'TEXT', NULL, 1, 100, 'READ', NULL, 0, '', 0)")
            db.execSQL("INSERT INTO messages VALUES ('m2', 'c1', 'Reply here', 'TEXT', NULL, 0, 200, 'READ', 'm1', 1, '❤️|😂', 0)")
            db.execSQL("INSERT INTO messages VALUES ('m3', 'c1', '', 'AUDIO', 'content://x/voice', 1, 300, 'DELIVERED', NULL, 0, '', 0)")
            db.version = 3
        } finally {
            db.close()
        }
    }

    @Test fun versionThreeChatsSurviveWithAnEmptyExtra() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-v3.db"
        context.deleteDatabase(name)
        createVersion3(context, name)
        val database = Room.databaseBuilder(context, WhatsuppDatabase::class.java, name)
            .addMigrations(*WhatsuppDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val contact = database.contactDao().getById("c1")
            assertEquals("Sam", contact?.name)
            assertEquals("Busy", contact?.about)
            assertTrue(contact?.isPinned == true)

            val rows = database.messageDao().listForContact("c1").sortedBy { it.timestamp }
            assertEquals(listOf("m1", "m2", "m3"), rows.map { it.id })
            assertEquals(listOf("Hello", "Reply here", ""), rows.map { it.body })
            assertEquals(listOf("TEXT", "TEXT", "AUDIO"), rows.map { it.kind })
            assertEquals("m1", rows[1].replyToId)
            assertTrue(rows[1].edited)
            assertEquals("❤️|😂", rows[1].reactions)
            assertEquals("content://x/voice", rows[2].attachmentUri)
            assertEquals("DELIVERED", rows[2].status)
            assertTrue(rows.all { it.extra == "" })
            assertFalse(rows.any { it.isDeleted })

            database.messageDao().insert(
                MessageEntity(
                    id = "m4", contactId = "c1", kind = "CALL", extra = "VOICE|MISSED|0", outgoing = false, timestamp = 400
                )
            )
            val again = database.messageDao().listForContact("c1").first { it.id == "m4" }
            assertEquals("VOICE|MISSED|0", again.extra)
            assertEquals("CALL", again.kind)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
