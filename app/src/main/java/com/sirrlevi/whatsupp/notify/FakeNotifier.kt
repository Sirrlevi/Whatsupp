package com.sirrlevi.whatsupp.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.sirrlevi.whatsupp.MainActivity
import com.sirrlevi.whatsupp.R

/**
 * Posts a local notification that looks like a grouped chat notification (app name + icon are Whatsupp's own).
 * It is shown on this phone only; the Reply button just dismisses it, nothing is ever sent.
 */
object FakeNotifier {
    const val ACTION_SHOW = "com.sirrlevi.whatsupp.FAKE_NOTIFICATION_SHOW"
    const val ACTION_READ = "com.sirrlevi.whatsupp.FAKE_NOTIFICATION_READ"
    const val ACTION_REPLY = "com.sirrlevi.whatsupp.FAKE_NOTIFICATION_REPLY"
    const val EXTRA_ID = "notification_id"
    const val KEY_REPLY = "reply_text"

    private const val GROUP = "whatsupp_demo_messages"
    private const val SUMMARY_ID = 4099
    private const val FIRST_ID = 4100
    private const val ACCENT = 0xFF00A884.toInt()
    private val AVATAR_COLORS = intArrayOf(0xFF6B7C93.toInt(), 0xFF8E6E95.toInt(), 0xFF5B8C85.toInt(), 0xFFB07A5C.toInt(), 0xFF7A8F5A.toInt(), 0xFF5C78B0.toInt())

    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /** Shows now, or after the configured delay (kept by the system alarm so it still fires if the app is closed). */
    fun trigger(context: Context, config: FakeNotificationConfig) {
        if (config.delaySeconds <= 0) {
            show(context, config)
            return
        }
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FakeNotificationReceiver::class.java).setAction(ACTION_SHOW)
        val pending = PendingIntent.getBroadcast(context, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + config.delaySeconds * 1000L, pending)
    }

    fun cancelScheduled(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FakeNotificationReceiver::class.java).setAction(ACTION_SHOW)
        alarm.cancel(PendingIntent.getBroadcast(context, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }

    fun clear(context: Context) {
        cancelScheduled(context)
        NotificationManagerCompat.from(context).apply {
            cancel(SUMMARY_ID)
            for (i in 0 until FakeNotificationConfig.MAX_CHATS) cancel(FIRST_ID + i)
        }
    }

    fun show(context: Context, config: FakeNotificationConfig) {
        if (needsPermission(context)) return
        val chats = config.activeChats
        if (chats.isEmpty()) return
        val manager = NotificationManagerCompat.from(context)
        val channelId = ensureChannel(context, config)
        clear(context)

        val whenMs = System.currentTimeMillis() - config.minutesAgo * 60_000L
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        chats.forEachIndexed { index, chat ->
            val id = FIRST_ID + index
            val lines = chat.messages.filter { it.isNotBlank() }
            val avatar = avatarBitmap(chat.name)
            val person = Person.Builder().setName(chat.name).setIcon(IconCompat.createWithBitmap(avatar)).build()
            val style = NotificationCompat.MessagingStyle(Person.Builder().setName("You").build())
            lines.forEachIndexed { i, line ->
                // Messages are spaced a minute apart and the last one carries the chosen time.
                style.addMessage(line, whenMs - (lines.size - 1 - i) * 60_000L, person)
            }
            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_whatsupp)
                .setColor(ACCENT)
                .setLargeIcon(avatar)
                .setStyle(style)
                .setContentTitle(chat.name)
                .setContentText(lines.last())
                .setNumber(lines.size)
                .setWhen(whenMs)
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(open)
                .setGroup(GROUP)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                .setOnlyAlertOnce(false)
            if (config.showActions) {
                val read = PendingIntent.getBroadcast(
                    context, id,
                    Intent(context, FakeNotificationReceiver::class.java).setAction(ACTION_READ).putExtra(EXTRA_ID, id),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val reply = PendingIntent.getBroadcast(
                    context, 1000 + id,
                    Intent(context, FakeNotificationReceiver::class.java).setAction(ACTION_REPLY).putExtra(EXTRA_ID, id),
                    replyFlags
                )
                builder.addAction(NotificationCompat.Action.Builder(0, "Mark as read", read).setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ).setShowsUserInterface(false).build())
                builder.addAction(
                    NotificationCompat.Action.Builder(0, "Reply", reply)
                        .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel("Reply").build())
                        .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                        .setShowsUserInterface(false)
                        .build()
                )
            }
            manager.notify(id, builder.build())
        }

        if (chats.size >= 2) {
            val summary = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_whatsupp)
                .setColor(ACCENT)
                .setContentTitle("Whatsupp")
                .setContentText(config.summaryText())
                .setStyle(NotificationCompat.InboxStyle().setSummaryText(config.summaryText()).also { s ->
                    chats.forEach { c -> s.addLine("${c.name}: ${c.messages.last { it.isNotBlank() }}") }
                })
                .setWhen(whenMs)
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(open)
                .setGroup(GROUP)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                .build()
            manager.notify(SUMMARY_ID, summary)
        }
    }

    /** Dismiss one demo notification (and the summary when it was the last one). */
    fun dismiss(context: Context, id: Int) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(id)
        val remaining = (0 until FakeNotificationConfig.MAX_CHATS).count { i ->
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.activeNotifications.any { it.id == FIRST_ID + i }
        }
        if (remaining == 0) manager.cancel(SUMMARY_ID)
    }

    private fun ensureChannel(context: Context, config: FakeNotificationConfig): String {
        val id = "demo_messages_${if (config.sound) "s" else "q"}${if (config.vibrate) "v" else "n"}"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(id) == null) {
                val channel = NotificationChannel(id, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Local demo notifications created from Settings → Notifications"
                    enableVibration(config.vibrate)
                    if (!config.sound) setSound(null, null)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
        return id
    }

    /** Round avatar with the first letter, because the demo chats have no photo. */
    private fun avatarBitmap(name: String): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = AVATAR_COLORS[(name.hashCode() and 0x7fffffff) % AVATAR_COLORS.size]
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = size * 0.46f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        canvas.drawText(letter, size / 2f, size / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
        return bmp
    }
}
