package com.sirrlevi.whatsupp.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sirrlevi.whatsupp.notify.FakeNotificationConfig
import com.sirrlevi.whatsupp.notify.FakeNotificationStore
import com.sirrlevi.whatsupp.notify.FakeNotifier

/**
 * Settings → Notifications: choose the message count and chat count shown on the demo notification
 * ("<n> messages from <m> chats"), when it appears, and pop it up on demand. It is posted by this app to this phone only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    dark: Boolean,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val bg = if (dark) Color(0xFF0B141A) else Color(0xFFF7F9FA)
    val bar = if (dark) Color(0xFF111B21) else Color(0xFFF0F2F5)
    val card = if (dark) Color(0xFF202C33) else Color(0xFFFFFFFF)
    val text = if (dark) Color(0xFFE9EDEF) else Color(0xFF111B21)
    val muted = if (dark) Color(0xFF8696A0) else Color(0xFF667781)
    val accent = if (dark) Color(0xFF00A884) else Color(0xFF008069)

    val context = LocalContext.current
    var config by remember { mutableStateOf(FakeNotificationStore.load(context)) }
    var messagesText by remember { mutableStateOf(config.messageCount.toString()) }
    var chatsText by remember { mutableStateOf(config.chatCount.toString()) }
    fun update(next: FakeNotificationConfig) {
        config = next
        FakeNotificationStore.save(context, next)
    }

    fun fire(cfg: FakeNotificationConfig) {
        FakeNotifier.trigger(context, cfg)
        onNotify(if (cfg.delaySeconds > 0) "Notification in ${delayLabel(cfg.delaySeconds)}" else "Notification shown")
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) fire(config) else onNotify("Allow notifications for Whatsupp in phone settings first")
    }

    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().height(58.dp).background(bar).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = text) }
            Text("Notifications", color = text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            // Preview of what will be posted: icon, app name + time, title, count line.
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(card).padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF25D366)))
                    Spacer(Modifier.width(10.dp))
                    Text("Whatsupp • ${ageLabel(config.minutesAgo)}", color = muted, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text("Whatsupp", color = text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(config.summaryText(), color = text, fontSize = 16.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("Shown on this phone only. Nothing is sent.", color = muted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (FakeNotifier.needsPermission(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else fire(config)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
                ) { Text(if (config.delaySeconds > 0) "Show in ${delayLabel(config.delaySeconds)}" else "Show now") }
                OutlinedButton(onClick = { FakeNotifier.clear(context); onNotify("Notification cleared") }, modifier = Modifier.weight(1f)) {
                    Text("Clear", color = text)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val test = config.copy(delaySeconds = 10)
                    if (FakeNotifier.needsPermission(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else fire(test)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Lock-screen test: show in 10 sec", color = text) }

            SectionTitle("Counts", muted)
            OutlinedTextField(
                value = messagesText,
                onValueChange = { v ->
                    val digits = v.filter { it.isDigit() }.take(5)
                    messagesText = digits
                    digits.toIntOrNull()?.takeIf { it >= 1 }?.let { update(config.copy(messageCount = it)) }
                },
                label = { Text("Messages") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 4, 10, 25, 50, 150, 500).forEach { n ->
                    FilterChip(selected = config.messageCount == n, onClick = { messagesText = n.toString(); update(config.copy(messageCount = n)) }, label = { Text("$n") })
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = chatsText,
                onValueChange = { v ->
                    val digits = v.filter { it.isDigit() }.take(5)
                    chatsText = digits
                    digits.toIntOrNull()?.takeIf { it >= 1 }?.let { update(config.copy(chatCount = it)) }
                },
                label = { Text("From chats") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3, 4, 5, 10, 20).forEach { n ->
                    FilterChip(selected = config.chatCount == n, onClick = { chatsText = n.toString(); update(config.copy(chatCount = n)) }, label = { Text("$n") })
                }
            }

            SectionTitle("When", muted)
            Text("Show after", color = text, fontSize = 15.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FakeNotificationConfig.DELAY_CHOICES.forEach { s ->
                    FilterChip(selected = config.delaySeconds == s, onClick = { update(config.copy(delaySeconds = s)) }, label = { Text(if (s == 0) "Instantly" else delayLabel(s)) })
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Time on the notification", color = text, fontSize = 15.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FakeNotificationConfig.AGE_CHOICES.forEach { m ->
                    FilterChip(selected = config.minutesAgo == m, onClick = { update(config.copy(minutesAgo = m)) }, label = { Text(ageLabel(m)) })
                }
            }

            SectionTitle("Notification type", muted)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    FakeNotificationConfig.STYLE_GROUPED to "Grouped",
                    FakeNotificationConfig.STYLE_NORMAL to "Normal",
                    FakeNotificationConfig.STYLE_MESSAGE to "Message",
                    FakeNotificationConfig.STYLE_STACK to "Group + 2"
                ).forEach { (type, label) ->
                    FilterChip(selected = config.style == type, onClick = { update(config.copy(style = type)) }, label = { Text(label) })
                }
            }
            Text(
                "Phones draw a pulled-down notification slightly differently depending on how it is posted. " +
                    "If an extra arrow or snooze icon shows, try another type. " +
                    "For the closest match to a real chat notification, use \"Show after 10 sec\" and lock the phone.",
                color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
            )

            SectionTitle("Style", muted)
            ToggleRow("Sound", config.sound, text) { update(config.copy(sound = it)) }
            ToggleRow("Vibrate", config.vibrate, text) { update(config.copy(vibrate = it)) }
            Text(
                "Sound and vibration can also be changed in the phone's own settings for this app (Messages channel).",
                color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun SectionTitle(label: String, color: Color) {
    Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, textColor: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = textColor, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun delayLabel(seconds: Int): String = if (seconds >= 60) "${seconds / 60} min" else "$seconds sec"

private fun ageLabel(minutes: Int): String = when (minutes) {
    0 -> "Now"
    1 -> "1 min ago"
    else -> "$minutes min ago"
}
