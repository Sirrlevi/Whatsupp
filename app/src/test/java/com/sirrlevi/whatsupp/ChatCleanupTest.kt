package com.sirrlevi.whatsupp

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sirrlevi.whatsupp.data.ChatCleanup
import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.ImportHistoryEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import com.sirrlevi.whatsupp.importer.ChatTransfer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** "Clear this chat" and "Delete chat" must wipe exactly the chosen chats and nothing else. */
@RunWith(RobolectricTestRunner::class)
class ChatCleanupTest {
    private lateinit var context: Context
    private lateinit var database: WhatsuppDatabase

    @Before fun open() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, WhatsuppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() {
        database.close()
    }

    private suspend fun chat(id: String, messages: Int, withHistory: Boolean = true) {
        database.contactDao().upsert(ContactEntity(id = id, name = "Name $id"))
        database.messageDao().insertAll(
            (0 until messages).map { MessageEntity(id = "$id-m$it", contactId = id, body = "hello $it", outgoing = it % 2 == 0, timestamp = it.toLong()) }
        )
        if (withHistory) {
            database.importHistoryDao().insert(
                ImportHistoryEntity(
                    id = "$id-h", contactId = id, sourceName = "file.txt", replaceExisting = true,
                    previousMessagesJson = "{}", importedMessagesJson = "{}",
                )
            )
        }
    }

    @Test fun clearChatEmptiesOnlyThatChatAndKeepsTheContact() = runBlocking {
        chat("a", 5)
        chat("b", 3)
        val removed = ChatCleanup.clearChat(database, "a")
        assertEquals(5, removed)
        assertEquals(0, database.messageDao().countForContact("a"))
        assertNotNull("the contact stays", database.contactDao().getById("a"))
        assertEquals(3, database.messageDao().countForContact("b"))
        val history = database.importHistoryDao().observeAll().first()
        assertEquals("Undo import must not bring the old messages back", listOf("b-h"), history.map { it.id })
    }

    @Test fun clearingAnEmptyChatIsHarmless() = runBlocking {
        chat("a", 0, withHistory = false)
        assertEquals(0, ChatCleanup.clearChat(database, "a"))
        assertNotNull(database.contactDao().getById("a"))
    }

    @Test fun deleteChatsRemovesContactsMessagesAndHistory() = runBlocking {
        chat("a", 4)
        chat("b", 2)
        chat("c", 6)
        val removed = ChatCleanup.deleteChats(database, listOf("a", "c", "unknown", "a"))
        assertEquals(2, removed)
        assertNull(database.contactDao().getById("a"))
        assertNull(database.contactDao().getById("c"))
        assertNotNull(database.contactDao().getById("b"))
        assertEquals(0, database.messageDao().countForContact("a"))
        assertEquals(0, database.messageDao().countForContact("c"))
        assertEquals(2, database.messageDao().countForContact("b"))
        assertEquals(listOf("b-h"), database.importHistoryDao().observeAll().first().map { it.id })
    }

    @Test fun deletingNothingChangesNothing() = runBlocking {
        chat("a", 2)
        assertEquals(0, ChatCleanup.deleteChats(database, emptyList()))
        assertEquals(2, database.messageDao().countForContact("a"))
    }

    @Test fun manyChatsAtOnceStayUnderTheSqlVariableLimit() = runBlocking {
        val ids = (0 until 1_200).map { "bulk-$it" }
        ids.forEach { database.contactDao().upsert(ContactEntity(id = it, name = it)) }
        chat("keep", 1, withHistory = false)
        assertEquals(1_200, ChatCleanup.deleteChats(database, ids))
        assertEquals(listOf("keep"), database.contactDao().listAll().map { it.id })
    }

    @Test fun importedMediaOfTheChatIsRemovedAndNothingElse() {
        val root = File(context.filesDir, ChatTransfer.MEDIA_DIR)
        File(root, "a").apply { mkdirs(); File(this, "IMG-1.jpg").writeText("x") }
        File(root, "b").apply { mkdirs(); File(this, "IMG-2.jpg").writeText("y") }
        val outside = File(context.filesDir, "keep.txt").apply { writeText("z") }
        ChatCleanup.removeImportedMedia(context, listOf("a", "..", "../keep.txt", ""))
        assertFalse(File(root, "a").exists())
        assertTrue(File(root, "b/IMG-2.jpg").exists())
        assertTrue("paths that climb out of the media folder are ignored", outside.exists())
    }

    @Test fun deletedChatsForgetTheirWallpaper() {
        val prefs = context.getSharedPreferences("whatsupp-chat-settings", Context.MODE_PRIVATE)
        prefs.edit().putString("wallpaper_a", "content://x").putString("wallpaper_b", "content://y").commit()
        ChatCleanup.removeChatSettings(context, listOf("a"))
        assertNull(prefs.getString("wallpaper_a", null))
        assertEquals("content://y", prefs.getString("wallpaper_b", null))
    }
}
