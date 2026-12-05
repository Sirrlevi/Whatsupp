package com.sirrlevi.whatsupp.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sirrlevi.whatsupp.MainActivity
import com.sirrlevi.whatsupp.R

/**
 * Posts one local notification in the collapsed "<n> messages from <m> chats" layout: app icon, app name, time,
 * the app name as title and the count line. It is shown on this phone only; nothing is sent anywhere.
 */
object FakeNotifier {
    const val ACTION_SHOW = "com.sirrlevi.whatsupp.FAKE_NOTIFICATION_SHOW"
    private const val NOTIFICATION_ID = 4100
    private const val GROUP_KEY = "whatsupp_demo_group"
    private const val ACCENT = 0xFF25D366.toInt()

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
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + config.delaySeconds * 1000L, scheduledIntent(context))
    }

    fun clear(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(scheduledIntent(context))
        NotificationManagerCompat.from(context).apply {
            cancel(NOTIFICATION_ID)
            cancel(NOTIFICATION_ID + 1)
            cancel(NOTIFICATION_ID + 2)
        }
    }

    fun show(context: Context, config: FakeNotificationConfig) {
        if (needsPermission(context)) return
        val channelId = ensureChannel(context, config)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val whenMs = System.currentTimeMillis() - config.minutesAgo * 60_000L
        // The same card is also used as the lock-screen version, so a locked phone that hides notification content
        // draws exactly this card (no arrow, no extra rows) instead of a generic placeholder.
        val publicVersion = baseBuilder(context, channelId, config, whenMs).build()
        val builder = baseBuilder(context, channelId, config, whenMs)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
        when (config.style) {
            FakeNotificationConfig.STYLE_STACK -> builder
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            FakeNotificationConfig.STYLE_GROUPED -> builder
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_ALL)
            FakeNotificationConfig.STYLE_MESSAGE -> builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
            else -> Unit
        }
        val manager = NotificationManagerCompat.from(context)
        if (config.style == FakeNotificationConfig.STYLE_STACK) {
            // Two quiet children so the summary is not an orphan; only the summary card is visible while the group is collapsed.
            for (i in 1..2) {
                manager.notify(
                    NOTIFICATION_ID + i,
                    NotificationCompat.Builder(context, channelId)
                        .setSmallIcon(R.drawable.ic_stat_whatsupp)
                        .setColor(ACCENT)
                        .setContentTitle("WhatsApp Prank")
                        .setContentText("New messages")
                        .setWhen(whenMs)
                        .setAutoCancel(true)
                        .setContentIntent(open)
                        .setGroup(GROUP_KEY)
                        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                        .build()
                )
            }
        }
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    private fun baseBuilder(context: Context, channelId: String, config: FakeNotificationConfig, whenMs: Long) =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_whatsupp)
            .setColor(ACCENT)
            .setContentTitle("WhatsApp Prank")
            .setContentText(config.summaryText())
            .setWhen(whenMs)
            .setShowWhen(true)

    private fun scheduledIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 1,
            Intent(context, FakeNotificationReceiver::class.java).setAction(ACTION_SHOW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun ensureChannel(context: Context, config: FakeNotificationConfig): String {
        val id = "demo_messages_${if (config.sound) "s" else "q"}${if (config.vibrate) "v" else "n"}"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(id) == null) {
                val channel = NotificationChannel(id, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Local demo notification created from Settings → Notifications"
                    enableVibration(config.vibrate)
                    if (!config.sound) setSound(null, null)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
        return id
    }
}
