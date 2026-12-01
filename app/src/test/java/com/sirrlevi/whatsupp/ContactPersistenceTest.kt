package com.sirrlevi.whatsupp

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContactPersistenceTest {
    @Test
    fun messageHistoryQueryReturnsEveryStoredRowWithoutFixedCountLimit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, WhatsuppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            database.contactDao().upsert(ContactEntity(id = "large-chat", name = "Large chat"))
            val allMessages = (0 until 4_000).map { index ->
                MessageEntity(
                    id = "large-$index",
                    contactId = "large-chat",
                    body = "Message $index",
                    outgoing = index % 2 == 0,
                    timestamp = index.toLong()
                )
            }
            database.messageDao().insertAll(allMessages)
            assertEquals(4_000, database.messageDao().listForContact("large-chat").size)
        } finally {
            database.close()
        }
    }
    @Test
    fun updatingContactDetailsDoesNotDeleteItsMessages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, WhatsuppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            database.contactDao().upsert(ContactEntity(id = "contact-1", name = "Before rename"))
            database.messageDao().insert(
                MessageEntity(
                    id = "message-1",
                    contactId = "contact-1",
                    body = "This conversation must survive a rename.",
                    outgoing = true
                )
            )

            database.contactDao().upsert(
                ContactEntity(id = "contact-1", name = "After rename", phone = "+91 99999 00000")
            )

            val messages = database.messageDao().listForContact("contact-1")
            assertEquals(1, messages.size)
            assertEquals("This conversation must survive a rename.", messages.single().body)
            assertEquals("After rename", database.contactDao().getById("contact-1")?.name)
        } finally {
            database.close()
        }
    }
}
