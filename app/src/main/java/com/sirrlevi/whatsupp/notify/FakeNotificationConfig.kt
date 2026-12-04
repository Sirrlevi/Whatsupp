package com.sirrlevi.whatsupp.notify

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One chat shown in the local demo notification: who "sent" it and the lines (one message per line). */
data class FakeChat(val name: String, val messages: List<String>)

/**
 * What the Settings → Notifications screen edits. Everything here is local: the notification is posted by this
 * app to this phone only. Nothing is sent to anybody.
 */
data class FakeNotificationConfig(
    val chats: List<FakeChat> = defaultChats(),
    val delaySeconds: Int = 0,
    /** How old the notification looks: 0 shows "Now". */
    val minutesAgo: Int = 0,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val showActions: Boolean = true
) {
    val activeChats: List<FakeChat> get() = chats.filter { it.name.isNotBlank() && it.messages.any { m -> m.isNotBlank() } }
    val totalMessages: Int get() = activeChats.sumOf { c -> c.messages.count { it.isNotBlank() } }

    /** Same wording the real app uses on the grouped notification: "4 messages from 4 chats" / "3 new messages". */
    fun summaryText(): String = summaryText(totalMessages, activeChats.size)

    companion object {
        fun summaryText(messages: Int, chats: Int): String = when {
            messages <= 0 -> ""
            chats <= 1 -> if (messages == 1) "1 new message" else "$messages new messages"
            else -> "$messages messages from $chats chats"
        }

        fun defaultChats() = listOf(
            FakeChat("Mummy", listOf("Khana kha liya")),
            FakeChat("Rahul", listOf("Bhai kal aa rha h na")),
            FakeChat("Priya", listOf("Dekh liya?")),
            FakeChat("College Group", listOf("Kal ka plan kya h"))
        )

        val DELAY_CHOICES = listOf(0, 5, 10, 30, 60, 300)
        val AGE_CHOICES = listOf(0, 1, 5, 30)
        const val MAX_CHATS = 10
    }
}

object FakeNotificationStore {
    private const val FILE = "whatsupp-notification"
    private const val KEY = "config"

    fun load(context: Context): FakeNotificationConfig {
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return FakeNotificationConfig()
        return try { fromJson(raw) } catch (_: Exception) { FakeNotificationConfig() }
    }

    fun save(context: Context, config: FakeNotificationConfig) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, toJson(config)).apply()
    }

    fun toJson(c: FakeNotificationConfig): String = JSONObject().apply {
        put("delay", c.delaySeconds)
        put("ago", c.minutesAgo)
        put("sound", c.sound)
        put("vibrate", c.vibrate)
        put("actions", c.showActions)
        put("chats", JSONArray().also { arr ->
            c.chats.forEach { chat ->
                arr.put(JSONObject().put("name", chat.name).put("messages", JSONArray(chat.messages)))
            }
        })
    }.toString()

    fun fromJson(raw: String): FakeNotificationConfig {
        val o = JSONObject(raw)
        val chats = o.optJSONArray("chats")?.let { arr ->
            (0 until arr.length()).map { i ->
                val item = arr.getJSONObject(i)
                val msgs = item.optJSONArray("messages")
                FakeChat(item.optString("name"), (0 until (msgs?.length() ?: 0)).map { msgs!!.getString(it) })
            }
        } ?: FakeNotificationConfig.defaultChats()
        return FakeNotificationConfig(
            chats = chats,
            delaySeconds = o.optInt("delay", 0),
            minutesAgo = o.optInt("ago", 0),
            sound = o.optBoolean("sound", true),
            vibrate = o.optBoolean("vibrate", true),
            showActions = o.optBoolean("actions", true)
        )
    }
}
