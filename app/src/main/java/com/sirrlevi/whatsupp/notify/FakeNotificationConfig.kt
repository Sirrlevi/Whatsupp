package com.sirrlevi.whatsupp.notify

import android.content.Context
import org.json.JSONObject

/**
 * What Settings → Notifications edits. The notification is posted by this app to this phone only; nothing is sent.
 * It reads like a grouped chat notification: "<messageCount> messages from <chatCount> chats".
 */
data class FakeNotificationConfig(
    val messageCount: Int = 4,
    val chatCount: Int = 4,
    val delaySeconds: Int = 0,
    /** How old the notification looks: 0 shows "Now". */
    val minutesAgo: Int = 0,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    /** How the notification is posted (see STYLE_*): phones draw some of these with an extra arrow / snooze icon. */
    val style: Int = STYLE_GROUPED
) {
    fun summaryText(): String = summaryText(messageCount, chatCount)

    companion object {
        const val MAX_COUNT = 99999
        const val STYLE_GROUPED = 0   // group-summary notification, the layout a bundled chat notification uses
        const val STYLE_NORMAL = 1    // plain notification
        const val STYLE_MESSAGE = 2   // plain notification marked as a message
        const val STYLE_STACK = 3     // group summary plus two quiet child notifications, like a bundle of chats

        /** "4 messages from 4 chats", "1 message from 1 chat", "150 messages from 1 chat". */
        fun summaryText(messages: Int, chats: Int): String {
            val m = if (messages == 1) "1 message" else "$messages messages"
            val c = if (chats == 1) "1 chat" else "$chats chats"
            return "$m from $c"
        }

        val DELAY_CHOICES = listOf(0, 5, 10, 30, 60, 300)
        val AGE_CHOICES = listOf(0, 1, 5, 30)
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
        put("messages", c.messageCount)
        put("chats", c.chatCount)
        put("delay", c.delaySeconds)
        put("ago", c.minutesAgo)
        put("sound", c.sound)
        put("vibrate", c.vibrate)
        put("style", c.style)
    }.toString()

    fun fromJson(raw: String): FakeNotificationConfig {
        val o = JSONObject(raw)
        return FakeNotificationConfig(
            messageCount = o.optInt("messages", 4).coerceIn(1, FakeNotificationConfig.MAX_COUNT),
            chatCount = o.optInt("chats", 4).coerceIn(1, FakeNotificationConfig.MAX_COUNT),
            delaySeconds = o.optInt("delay", 0),
            minutesAgo = o.optInt("ago", 0),
            sound = o.optBoolean("sound", true),
            vibrate = o.optBoolean("vibrate", true),
            style = o.optInt("style", FakeNotificationConfig.STYLE_GROUPED).coerceIn(0, 3)
        )
    }
}
