package com.sirrlevi.whatsupp.data

import android.content.Context
import androidx.room.withTransaction
import com.sirrlevi.whatsupp.importer.ChatTransfer
import java.io.File

/**
 * Wiping chats: "Clear this chat" empties one conversation but keeps the contact, "Delete chat" removes the whole
 * conversation together with the contact entry of the chat list. Both also drop what "Undo import" could bring back
 * (otherwise an old import would refill a chat that was just wiped) and the imported media files of the chat.
 */
object ChatCleanup {
    /** Largest number of ids handed to one SQL statement (SQLite allows 999 variables). */
    private const val CHUNK = 500

    /** Removes every message of the chat. The contact, its avatar and its chat settings stay. Returns how many messages went. */
    suspend fun clearChat(database: WhatsuppDatabase, contactId: String): Int = database.withTransaction {
        val count = database.messageDao().countForContact(contactId)
        database.messageDao().deleteForContact(contactId)
        database.importHistoryDao().deleteForContact(contactId)
        count
    }

    /** Removes these chats completely: the contact and, through the cascade, all its messages and import history. */
    suspend fun deleteChats(database: WhatsuppDatabase, contactIds: Collection<String>): Int {
        val ids = contactIds.distinct()
        if (ids.isEmpty()) return 0
        return database.withTransaction {
            var removed = 0
            for (chunk in ids.chunked(CHUNK)) {
                val existing = chunk.count { database.contactDao().getById(it) != null }
                database.contactDao().deleteByIds(chunk)
                removed += existing
            }
            removed
        }
    }

    /** Deletes the media files that an import stored for these chats (only inside the app's own folder). */
    fun removeImportedMedia(context: Context, contactIds: Collection<String>) {
        val root = File(context.filesDir, ChatTransfer.MEDIA_DIR)
        for (id in contactIds.distinct()) {
            if (!isPlainName(id)) continue
            runCatching { File(root, id).deleteRecursively() }
        }
    }

    /** Forgets the per-chat wallpaper of deleted chats. */
    fun removeChatSettings(context: Context, contactIds: Collection<String>) {
        val prefs = context.getSharedPreferences("whatsupp-chat-settings", Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (id in contactIds.distinct()) editor.remove("wallpaper_$id")
        editor.apply()
    }

    private fun isPlainName(id: String) = id.isNotBlank() && id != "." && id != ".." && '/' !in id && '\\' !in id
}
