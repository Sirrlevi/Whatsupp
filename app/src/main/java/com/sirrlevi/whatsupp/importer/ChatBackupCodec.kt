package com.sirrlevi.whatsupp.importer

import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val contacts: List<ContactEntity>,
    val messages: List<MessageEntity>,
    /** Keys "m:<messageId>" and "a:<contactId>" -> path of the file inside the backup archive. */
    val entries: Map<String, String>,
)

/** The JSON inside a Whatsupp backup archive: everything about contacts and messages, including ticks, replies and reactions. */
object ChatBackupCodec {
    const val FORMAT = "whatsupp-backup"
    const val VERSION = 1
    const val JSON_NAME = "backup.json"

    fun encode(contacts: List<ContactEntity>, messages: List<MessageEntity>, entries: Map<String, String>): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        val contactArray = JSONArray()
        for (c in contacts) {
            contactArray.put(
                JSONObject()
                    .put("id", c.id).put("name", c.name).put("phone", c.phone)
                    .put("avatarUri", c.avatarUri ?: JSONObject.NULL)
                    .put("avatarEntry", entries["a:${c.id}"] ?: JSONObject.NULL)
                    .put("about", c.about).put("createdAt", c.createdAt)
                    .put("isPinned", c.isPinned).put("notificationsEnabled", c.notificationsEnabled)
                    .put("mediaVisibility", c.mediaVisibility).put("disappearingMessages", c.disappearingMessages)
                    .put("chatLocked", c.chatLocked).put("isArchived", c.isArchived)
            )
        }
        root.put("contacts", contactArray)
        val messageArray = JSONArray()
        for (m in messages) {
            messageArray.put(
                JSONObject()
                    .put("id", m.id).put("contactId", m.contactId).put("body", m.body).put("kind", m.kind)
                    .put("attachmentUri", m.attachmentUri ?: JSONObject.NULL)
                    .put("mediaEntry", entries["m:${m.id}"] ?: JSONObject.NULL)
                    .put("outgoing", m.outgoing).put("timestamp", m.timestamp).put("status", m.status)
                    .put("replyToId", m.replyToId ?: JSONObject.NULL)
                    .put("edited", m.edited).put("reactions", m.reactions).put("isDeleted", m.isDeleted)
                    .put("extra", m.extra)
            )
        }
        root.put("messages", messageArray)
        return root.toString()
    }

    fun decode(json: String): BackupData {
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("This file is not a Whatsupp backup.")
        }
        if (root.optString("format") != FORMAT) throw IllegalArgumentException("This file is not a Whatsupp backup.")
        if (root.optInt("version", 0) > VERSION) throw IllegalArgumentException("This backup was made by a newer Whatsupp. Update the app first.")
        val entries = LinkedHashMap<String, String>()
        val contacts = ArrayList<ContactEntity>()
        val contactArray = root.optJSONArray("contacts") ?: JSONArray()
        for (i in 0 until contactArray.length()) {
            val o = contactArray.getJSONObject(i)
            val id = o.getString("id")
            if (!o.isNull("avatarEntry")) entries["a:$id"] = o.getString("avatarEntry")
            contacts += ContactEntity(
                id = id,
                name = o.getString("name"),
                phone = o.optString("phone", ""),
                avatarUri = if (o.isNull("avatarUri")) null else o.getString("avatarUri"),
                about = o.optString("about", "Available"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                isPinned = o.optBoolean("isPinned", false),
                notificationsEnabled = o.optBoolean("notificationsEnabled", true),
                mediaVisibility = o.optBoolean("mediaVisibility", true),
                disappearingMessages = o.optBoolean("disappearingMessages", false),
                chatLocked = o.optBoolean("chatLocked", false),
                isArchived = o.optBoolean("isArchived", false),
            )
        }
        val messages = ArrayList<MessageEntity>()
        val messageArray = root.optJSONArray("messages") ?: JSONArray()
        for (i in 0 until messageArray.length()) {
            val o = messageArray.getJSONObject(i)
            val id = o.getString("id")
            if (!o.isNull("mediaEntry")) entries["m:$id"] = o.getString("mediaEntry")
            messages += MessageEntity(
                id = id,
                contactId = o.getString("contactId"),
                body = o.optString("body", ""),
                kind = o.optString("kind", "TEXT"),
                attachmentUri = if (o.isNull("attachmentUri")) null else o.getString("attachmentUri"),
                outgoing = o.optBoolean("outgoing", false),
                timestamp = o.optLong("timestamp", 0L),
                status = o.optString("status", "READ"),
                replyToId = if (o.isNull("replyToId")) null else o.getString("replyToId"),
                edited = o.optBoolean("edited", false),
                reactions = o.optString("reactions", ""),
                isDeleted = o.optBoolean("isDeleted", false),
                extra = o.optString("extra", ""),
            )
        }
        return BackupData(contacts, messages, entries)
    }
}
