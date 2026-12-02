package com.sirrlevi.whatsupp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY isPinned DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ContactEntity?

    // REPLACE deletes the parent row first; messages have ON DELETE CASCADE, so that wipes the chat.
    // Room's @Upsert updates existing contacts without triggering the cascade.
    @Upsert
    suspend fun upsert(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun delete(id: String)

    // Messages and import history of these contacts go with them (ON DELETE CASCADE).
    @Query("DELETE FROM contacts WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM contacts")
    suspend fun deleteAll()

    @Query("SELECT * FROM contacts")
    suspend fun listAll(): List<ContactEntity>
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE contactId = :contactId ORDER BY timestamp ASC")
    fun observeForContact(contactId: String): Flow<List<MessageEntity>>

    @Query("""
        SELECT m.* FROM messages AS m
        WHERE NOT EXISTS (
            SELECT 1 FROM messages AS newer
            WHERE newer.contactId = m.contactId
              AND (newer.timestamp > m.timestamp OR (newer.timestamp = m.timestamp AND newer.id > m.id))
        )
        ORDER BY m.timestamp DESC
    """)
    fun observeLatestForAllContacts(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE contactId = :contactId ORDER BY timestamp DESC LIMIT 1")
    suspend fun latestForContact(contactId: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<MessageEntity>)

    @Query("SELECT * FROM messages WHERE contactId = :contactId ORDER BY timestamp ASC")
    suspend fun listForContact(contactId: String): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY timestamp ASC")
    suspend fun listAll(): List<MessageEntity>

    @Query("DELETE FROM messages WHERE contactId = :contactId")
    suspend fun deleteForContact(contactId: String)

    @Update
    suspend fun update(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM messages WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM messages WHERE contactId = :contactId")
    suspend fun countForContact(contactId: String): Int
}

@Dao
interface ImportHistoryDao {
    @Query("SELECT * FROM import_history ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ImportHistoryEntity>>

    @Query("SELECT * FROM import_history WHERE undone = 0 ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestApplied(): ImportHistoryEntity?

    // When several imports have been undone, redo them in their original chronological order.
    @Query("SELECT * FROM import_history WHERE undone = 1 ORDER BY createdAt ASC LIMIT 1")
    suspend fun earliestUndone(): ImportHistoryEntity?

    @Insert
    suspend fun insert(entry: ImportHistoryEntity)

    @Query("UPDATE import_history SET undone = 1 WHERE id = :id")
    suspend fun markUndone(id: String)

    @Query("UPDATE import_history SET undone = 0 WHERE id = :id")
    suspend fun markApplied(id: String)

    @Query("DELETE FROM import_history WHERE undone = 1")
    suspend fun clearRedoHistory()

    @Query("DELETE FROM import_history WHERE contactId = :contactId")
    suspend fun deleteForContact(contactId: String)

    @Query("DELETE FROM import_history WHERE id NOT IN (SELECT id FROM import_history ORDER BY createdAt DESC LIMIT 20)")
    suspend fun trimHistory()
}
