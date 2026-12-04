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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sirrlevi.whatsupp.notify.FakeChat
import com.sirrlevi.whatsupp.notify.FakeNotificationConfig
import com.sirrlevi.whatsupp.notify.FakeNotificationStore
import com.sirrlevi.whatsupp.notify.FakeNotifier

/**
 * Settings → Notifications: set up a local demo notification (how many chats and messages, who from, how old it looks,
 * sound/vibration, delay) and pop it up on demand. The notification is posted by this app to this phone only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    dark: Boolean,
    contactNames: List<String>,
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
    var showContactPicker by remember { mutableStateOf(false) }
    fun update(next: FakeNotificationConfig) {
        config = next
        FakeNotificationStore.save(context, next)
    }

    fun fire(cfg: FakeNotificationConfig) {
        if (cfg.activeChats.isEmpty()) {
            onNotify("Add at least one chat with a message")
            return
        }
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
            // Live preview of the grouped (collapsed) notification text.
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(accent))
                    Spacer(Modifier.width(8.dp))
                    Text("Whatsupp • ${ageLabel(config.minutesAgo)}", color = muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text("Whatsupp", color = text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(config.summaryText().ifBlank { "Add a chat with a message" }, color = text, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Shown on this phone only. Nothing is sent and the Reply button only closes it.",
                color = muted, fontSize = 12.sp
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (FakeNotifier.needsPermission(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else fire(config)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
                ) { Text(if (config.delaySeconds > 0) "Show in ${delayLabel(config.delaySeconds)}" else "Show now") }
                OutlinedButton(onClick = { FakeNotifier.clear(context); onNotify("Notifications cleared") }, modifier = Modifier.weight(1f)) {
                    Text("Clear", color = text)
                }
            }

            SectionTitle("Chats (${config.chats.size}/${FakeNotificationConfig.MAX_CHATS})", muted)
            config.chats.forEachIndexed { index, chat ->
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(card).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = chat.name,
                            onValueChange = { v -> update(config.copy(chats = config.chats.toMutableList().also { it[index] = chat.copy(name = v) })) },
                            label = { Text("Sender / group name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { update(config.copy(chats = config.chats.toMutableList().also { it.removeAt(index) })) }) {
                            Icon(Icons.Default.Delete, "Remove chat", tint = muted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = chat.messages.joinToString("\n"),
                        onValueChange = { v -> update(config.copy(chats = config.chats.toMutableList().also { it[index] = chat.copy(messages = v.split("\n")) })) },
                        label = { Text("Messages (one per line)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val count = chat.messages.count { it.isNotBlank() }
                    Text(if (count == 1) "1 message" else "$count messages", color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { update(config.copy(chats = config.chats + FakeChat("", listOf("")))) },
                    enabled = config.chats.size < FakeNotificationConfig.MAX_CHATS
                ) { Icon(Icons.Default.Add, null, tint = text); Spacer(Modifier.width(6.dp)); Text("Add chat", color = text) }
                OutlinedButton(
                    onClick = { showContactPicker = true },
                    enabled = config.chats.size < FakeNotificationConfig.MAX_CHATS && contactNames.isNotEmpty()
                ) { Text("From contacts", color = text) }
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

            SectionTitle("Style", muted)
            ToggleRow("Sound", config.sound, text) { update(config.copy(sound = it)) }
            ToggleRow("Vibrate", config.vibrate, text) { update(config.copy(vibrate = it)) }
            ToggleRow("Mark as read and Reply buttons", config.showActions, text) { update(config.copy(showActions = it)) }
            Text(
                "Sound and vibration can also be changed in the phone's own settings for this app (Messages channel).",
                color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    if (showContactPicker) {
        val taken = config.chats.map { it.name }.toSet()
        AlertDialog(
            onDismissRequest = { showContactPicker = false },
            title = { Text("Add from contacts") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    contactNames.filter { it !in taken }.forEach { name ->
                        Text(
                            name, color = text, fontSize = 16.sp,
                            modifier = Modifier.fillMaxWidth().clickable {
                                update(config.copy(chats = config.chats + FakeChat(name, listOf("Hi"))))
                                showContactPicker = false
                            }.padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showContactPicker = false }) { Text("Close") } }
        )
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
