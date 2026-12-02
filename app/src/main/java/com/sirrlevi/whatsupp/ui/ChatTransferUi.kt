package com.sirrlevi.whatsupp.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.ImportHistoryEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import com.sirrlevi.whatsupp.importer.ChatSource
import com.sirrlevi.whatsupp.importer.ChatTransfer
import com.sirrlevi.whatsupp.importer.DateOrder
import com.sirrlevi.whatsupp.importer.ExportFormat
import com.sirrlevi.whatsupp.importer.ExportSummary
import com.sirrlevi.whatsupp.importer.ImportOptions
import com.sirrlevi.whatsupp.importer.WhatsAppExportParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * State and dialogs of "Import / export chats". Create it with [rememberChatTransferHost], call [openHub] from a menu and
 * draw [Dialogs] once near the root of the screen.
 */
internal class ChatTransferHost(
    private val context: Context,
    private val scope: CoroutineScope,
    private val database: WhatsuppDatabase,
) {
    var contacts: List<ContactEntity> = emptyList()
    var notify: (String) -> Unit = {}
    var openChat: (ContactEntity) -> Unit = {}

    // Set by rememberChatTransferHost: they start the system file pickers.
    var pickChatFile: () -> Unit = {}
    var pickBackupFile: () -> Unit = {}
    var createTextFile: (String) -> Unit = {}
    var createZipFile: (String) -> Unit = {}
    var createBackupFile: (String) -> Unit = {}

    private var hubOpen by mutableStateOf(false)
    private var presetContact by mutableStateOf<ContactEntity?>(null)
    private var pendingImport by mutableStateOf<ChatSource?>(null)
    private var exportDialog by mutableStateOf(false)
    private var busy by mutableStateOf<String?>(null)
    private var exportFormat = ExportFormat.TEXT

    /** [preset] is the chat the menu was opened from, or null when opened from the chat list. */
    fun openHub(preset: ContactEntity?) {
        presetContact = preset
        hubOpen = true
    }

    /** A chat file arrived (picked, or shared into the app). */
    fun importFile(uri: Uri, preset: ContactEntity? = presetContact) {
        presetContact = preset
        hubOpen = false
        scope.launch {
            busy = "Reading the chat file…"
            try {
                pendingImport = ChatTransfer.open(context, uri)
                if (pendingImport?.parsed?.messages.isNullOrEmpty()) {
                    pendingImport = null
                    notify("No messages were found in this file. Use WhatsApp's Export chat (.txt or .zip).")
                }
            } catch (e: Exception) {
                notify("Could not read this file: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }

    fun restoreFile(uri: Uri) {
        hubOpen = false
        scope.launch {
            busy = "Restoring backup…"
            try {
                val result = ChatTransfer.restoreBackup(context, database, uri)
                notify("Restored ${result.messages} messages in ${result.contacts} chats")
            } catch (e: Exception) {
                notify("Could not restore: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }

    fun exportTarget(uri: Uri) {
        val contact = presetContact ?: return
        val format = exportFormat
        scope.launch {
            busy = "Exporting…"
            try {
                ChatTransfer.exportChat(context, database, contact, uri, format)
                notify("Chat exported")
            } catch (e: Exception) {
                notify("Could not export: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }

    fun backupTarget(uri: Uri) {
        scope.launch {
            busy = "Backing up all chats…"
            try {
                ChatTransfer.exportBackup(context, database, uri)
                notify("Backup saved")
            } catch (e: Exception) {
                notify("Could not back up: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }

    private fun undoImport() {
        scope.launch {
            busy = "Undoing last import…"
            try {
                val result = ChatTransfer.undoLastImport(context, database)
                notify("Undid ${result.messageCount} imported messages from ${result.sourceName}")
                database.contactDao().getById(result.contactId)?.let(openChat)
            } catch (e: Exception) {
                notify("Undo failed: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }

    private fun redoImport() {
        scope.launch {
            busy = "Redoing import…"
            try {
                val result = ChatTransfer.redoLastImport(context, database)
                notify("Redid ${result.messageCount} messages from ${result.sourceName}")
                database.contactDao().getById(result.contactId)?.let(openChat)
            } catch (e: Exception) {
                notify("Redo failed: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }

    private fun restoreLocalBackup(previous: Boolean) {
        scope.launch {
            busy = if (previous) "Restoring previous local backup…" else "Restoring local backup…"
            try {
                val result = ChatTransfer.restoreLocalBackup(context, database, previous)
                notify("Restored ${result.messages} messages in ${result.contacts} chats from local backup")
            } catch (e: Exception) {
                notify("Local restore failed: ${e.message ?: "unknown error"}")
            } finally {
                busy = null
            }
        }
    }
    @Composable
    fun Dialogs() {
        val history by database.importHistoryDao().observeAll().collectAsState(initial = emptyList())
        if (hubOpen) HubDialog(history)
        if (exportDialog) ExportDialog()
        pendingImport?.let { source ->
            ImportOptionsDialog(source)
        }
        busy?.let { text ->
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = { Text(text) },
                text = { CircularProgressIndicator(Modifier.size(32.dp)) }
            )
        }
    }

    // ------------------------------------------------------------------ dialogs

    @Composable
    private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    @Composable
    private fun HubDialog(history: List<ImportHistoryEntity>) {
        val preset = presetContact
        val nextUndo = history.firstOrNull { !it.undone }
        val nextRedo = history.lastOrNull { it.undone }
        AlertDialog(
            onDismissRequest = { hubOpen = false },
            title = { Text("Import / export chats") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (preset != null) {
                        Text("Chat: ${preset.name}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ActionRow(
                        "Import a WhatsApp chat",
                        "Pick the .txt or .zip from WhatsApp → Export chat. Messages come in with their dates and times."
                    ) { pickChatFile() }
                    if (preset != null) {
                        ActionRow("Export this chat", "Save it as a text file, a zip with media, or a full backup.") {
                            hubOpen = false
                            exportDialog = true
                        }
                    }
                    ActionRow("Restore a backup", "Bring back chats from a Whatsupp backup (.zip).") { pickBackupFile() }
                    ActionRow("Back up all chats", "Save every chat, with ticks, replies and reactions, into one zip.") {
                        hubOpen = false
                        createBackupFile("Whatsupp backup ${SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())}.zip")
                    }
                    if (nextUndo != null) {
                        ActionRow("Undo last import", "Restore the previous chat and remove the imported batch: ${nextUndo.sourceName}") {
                            hubOpen = false
                            undoImport()
                        }
                    }
                    if (nextRedo != null) {
                        ActionRow("Redo import", "Reapply the undone batch: ${nextRedo.sourceName}") {
                            hubOpen = false
                            redoImport()
                        }
                    }
                    if (ChatTransfer.hasLocalBackup(context)) {
                        ActionRow("Restore latest local backup", "Recover the most recent automatic on-device snapshot.") {
                            hubOpen = false
                            restoreLocalBackup(previous = false)
                        }
                    }
                    if (ChatTransfer.hasLocalBackup(context, previous = true)) {
                        ActionRow("Restore previous local backup", "Recover the snapshot from before the latest backup.") {
                            hubOpen = false
                            restoreLocalBackup(previous = true)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { hubOpen = false }) { Text("Close") } }
        )
    }

    @Composable
    private fun ExportDialog() {
        val contact = presetContact ?: run { exportDialog = false; return }
        var selected by remember { mutableStateOf(ExportFormat.TEXT) }
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            title = { Text("Export ${contact.name}") },
            text = {
                Column {
                    @Composable
                    fun choice(format: ExportFormat, title: String, subtitle: String) {
                        Row(
                            Modifier.fillMaxWidth().clickable { selected = format }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected == format, onClick = { selected = format })
                            Column(Modifier.weight(1f)) {
                                Text(title, fontWeight = FontWeight.SemiBold)
                                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    choice(ExportFormat.TEXT, "Text file (.txt)", "WhatsApp layout. Photos and videos are written as <Media omitted>.")
                    choice(ExportFormat.ZIP_WITH_MEDIA, "Zip with media (.zip)", "The text file plus the photos, videos, voice notes and files.")
                    choice(ExportFormat.BACKUP, "Whatsupp backup (.zip)", "Keeps ticks, replies and reactions. Restore it from this menu.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exportFormat = selected
                    exportDialog = false
                    val name = ChatTransfer.exportFileName(contact, selected)
                    if (selected == ExportFormat.TEXT) createTextFile(name) else createZipFile(name)
                }) { Text("Export") }
            },
            dismissButton = { TextButton(onClick = { exportDialog = false }) { Text("Cancel") } }
        )
    }

    @Composable
    private fun ImportOptionsDialog(source: ChatSource) {
        val preset = presetContact
        var dateOrder by remember(source) { mutableStateOf<DateOrder?>(null) }
        val parsed = remember(source, dateOrder) {
            if (dateOrder == null) source.parsed else WhatsAppExportParser.parse(source.text, dateOrder)
        }
        val people = parsed.participants.map { it.name }
        val titleName = source.titleName

        // Never match on the current user's own participant name: that name is shared by many exports.
        // Prefer the WhatsApp filename's contact title, then a unique non-self participant match.
        val suggestedMe = WhatsAppExportParser.guessMe(parsed.participants, null, titleName)
        val otherNames = if (suggestedMe != null) parsed.participants.map { it.name }.filterNot { it.equals(suggestedMe, ignoreCase = true) } else emptyList()
        val matching = remember(source, contacts, parsed.participants) {
            val titleMatches = contacts.filter { titleName != null && it.name.equals(titleName, ignoreCase = true) }
            val participantMatches = contacts.filter { c -> otherNames.any { it.equals(c.name, ignoreCase = true) } }
            when {
                titleMatches.size == 1 -> titleMatches.single()
                titleMatches.isNotEmpty() -> null
                participantMatches.distinctBy { it.id }.size == 1 -> participantMatches.distinctBy { it.id }.single()
                else -> null
            }
        }
        var destinationId by remember(source) { mutableStateOf<String?>(preset?.id ?: matching?.id) }
        val destination = contacts.firstOrNull { it.id == destinationId }
        var me by remember(source) {
            mutableStateOf(
                WhatsAppExportParser.guessMe(parsed.participants, destination?.name, titleName) ?: people.firstOrNull().orEmpty()
            )
        }
        val others = people.filter { it != me }
        var newName by remember(source) { mutableStateOf(titleName ?: otherNames.firstOrNull() ?: "Imported chat") }
        var status by remember(source) { mutableStateOf("READ") }
        var keepOmitted by remember(source) { mutableStateOf(false) }
        var keepNotices by remember(source) { mutableStateOf(true) }
        val dateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale.ENGLISH) }

        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import chat") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val first = parsed.messages.firstOrNull()?.timestamp
                    val last = parsed.messages.lastOrNull()?.timestamp
                    Text(
                        if (first == null || last == null) {
                            "No message has a valid date this way. Try the other date format."
                        } else {
                            "${parsed.messages.size} messages · ${dateFormat.format(Date(first))} to ${dateFormat.format(Date(last))}" +
                                (if (parsed.messages.any { it.attachmentName != null }) " · with media" else "")
                        },
                        fontWeight = FontWeight.SemiBold
                    )

                    Text("Import into", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (preset != null) {
                        Text(preset.name)
                    } else {
                        Column {
                            contacts.forEach { c ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { destinationId = c.id },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = destinationId == c.id, onClick = { destinationId = c.id })
                                    Text(c.name)
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().clickable { destinationId = null },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = destinationId == null, onClick = { destinationId = null })
                                Text("New contact:")
                                Spacer(Modifier.width(6.dp))
                                if (destinationId == null) {
                                    androidx.compose.material3.OutlinedTextField(
                                        value = newName, onValueChange = { newName = it }, singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Text(newName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Text("Which one is you? (their messages show on the right)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column {
                        people.forEach { name ->
                            Row(
                                Modifier.fillMaxWidth().clickable { me = name },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = me == name, onClick = { me = name })
                                Text(name)
                            }
                        }
                    }

                    if (parsed.dateOrderAmbiguous || dateOrder != null || source.parsed.messages.size != parsed.messages.size) {
                        Text("Dates like 01/02/2024 are…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = parsed.dateOrder == DateOrder.DAY_FIRST,
                                onClick = { dateOrder = DateOrder.DAY_FIRST },
                                label = { Text("1 Feb (day/month)") }
                            )
                            FilterChip(
                                selected = parsed.dateOrder == DateOrder.MONTH_FIRST,
                                onClick = { dateOrder = DateOrder.MONTH_FIRST },
                                label = { Text("2 Jan (month/day)") }
                            )
                        }
                    }

                    Text("Ticks on your messages (when the file does not say)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = status == "READ", onClick = { status = "READ" }, label = { Text("Seen") })
                        FilterChip(selected = status == "DELIVERED", onClick = { status = "DELIVERED" }, label = { Text("Delivered") })
                        FilterChip(selected = status == "SENT", onClick = { status = "SENT" }, label = { Text("Sent") })
                    }

                    val summary = remember(parsed, source) { ExportSummary.of(parsed, source.mediaNames, source.isZip) }
                    Text(summary.describe(), fontSize = 12.sp)
                    if (summary.missingMedia.isNotEmpty()) {
                        Text(summary.describeMissing(), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                    if (parsed.messages.any { it.omitted || it.attachmentName != null }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Keep a text line for media that is missing", Modifier.weight(1f))
                            Switch(checked = keepOmitted, onCheckedChange = { keepOmitted = it })
                        }
                    }

                    if (parsed.systemMessages.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Keep centred notices and missed calls (${parsed.systemMessages.size})",
                                Modifier.weight(1f)
                            )
                            Switch(checked = keepNotices, onCheckedChange = { keepNotices = it })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = parsed.messages.isNotEmpty() && me.isNotBlank() && (destinationId != null || newName.isNotBlank()),
                    onClick = {
                        pendingImport = null
                        scope.launch {
                            busy = "Importing ${parsed.messages.size} messages…"
                            try {
                                val target = destination ?: ContactEntity(
                                    id = UUID.randomUUID().toString(), name = newName.trim()
                                ).also { database.contactDao().upsert(it) }
                                val result = ChatTransfer.importInto(
                                    context, database, target.id, source,
                                    ImportOptions(me, status, keepOmitted, keepNotices = keepNotices), parsed
                                )
                                val extra = buildList {
                                    if (result.attachedMedia > 0) add("${result.attachedMedia} media files")
                                    if (result.skippedOmittedMedia > 0) add("${result.skippedOmittedMedia} media lines skipped")
                                }
                                notify(
                                    if (result.imported == 0) {
                                        "These messages are already in ${target.name}; nothing was deleted or changed"
                                    } else {
                                        "Added ${result.imported} messages to ${target.name}" +
                                            if (extra.isEmpty()) "" else " (${extra.joinToString(", ")})"
                                    }
                                )
                                openChat(target)
                            } catch (e: Exception) {
                                notify("Import failed: ${e.message ?: "unknown error"}")
                            } finally {
                                busy = null
                            }
                        }
                    }
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun rememberChatTransferHost(
    database: WhatsuppDatabase,
    contacts: List<ContactEntity>,
    notify: (String) -> Unit,
    openChat: (ContactEntity) -> Unit,
): ChatTransferHost {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val host = remember(database) { ChatTransferHost(context, scope, database) }
    host.contacts = contacts
    host.notify = notify
    host.openChat = openChat

    val chatPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) host.importFile(uri)
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) host.restoreFile(uri)
    }
    val textTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) host.exportTarget(uri)
    }
    val zipTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) host.exportTarget(uri)
    }
    val backupTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) host.backupTarget(uri)
    }
    host.pickChatFile = { chatPicker.launch(arrayOf("text/plain", "application/zip", "application/x-zip-compressed", "application/octet-stream")) }
    host.pickBackupFile = { backupPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
    host.createTextFile = { textTarget.launch(it) }
    host.createZipFile = { zipTarget.launch(it) }
    host.createBackupFile = { backupTarget.launch(it) }
    return host
}
