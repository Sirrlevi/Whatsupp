package com.sirrlevi.whatsupp.importer

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.sirrlevi.whatsupp.chat.VoiceInfo
import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.data.ImportHistoryEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A chat export that was opened: the parsed lines plus what is needed to read it again or to fetch its media. */
class ChatSource(
    val uri: Uri,
    val fileName: String?,
    val isZip: Boolean,
    val text: String,
    val parsed: ParsedExport,
    /** File names (without folders) of everything else inside the zip. */
    val mediaNames: Set<String>,
) {
    val titleName: String? get() = WhatsAppExportParser.titleFromFileName(fileName)
}

enum class ExportFormat { TEXT, ZIP_WITH_MEDIA, BACKUP }

data class ImportResult(
    val imported: Int,
    val skippedOmittedMedia: Int,
    val skippedEmpty: Int,
    val attachedMedia: Int,
    val systemLines: Int,
)

data class RestoreResult(val contacts: Int, val messages: Int)

data class ImportHistoryActionResult(val contactId: String, val sourceName: String, val messageCount: Int)

/** Everything that touches files: reading exports, copying media, writing exports and backups. */
object ChatTransfer {
    private const val MAX_TEXT_BYTES = 80 * 1024 * 1024
    internal const val MEDIA_DIR = "imported-media"
    private const val RESTORED_DIR = "restored-media"
    private const val LOCAL_BACKUP_DIR = "local-backups"
    private val localBackupMutex = Mutex()

    fun displayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        val queried: String? = try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
        return queried ?: uri.lastPathSegment
    }

    private fun InputStream.readLimited(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            if (out.size() + count > max) throw IOException("This file is too large to be a chat export.")
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun isZip(context: Context, uri: Uri): Boolean {
        val head = ByteArray(4)
        val read = context.contentResolver.openInputStream(uri)?.use { it.read(head) } ?: return false
        return read == 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() && head[2].toInt() == 3 && head[3].toInt() == 4
    }

    private fun decode(bytes: ByteArray): String {
        val text = bytes.toString(Charsets.UTF_8)
        return text.removePrefix("﻿")
    }

    /** Opens a chat export (.txt, or the .zip that WhatsApp makes when media is included). */
    suspend fun open(context: Context, uri: Uri, forcedOrder: DateOrder? = null): ChatSource = withContext(Dispatchers.IO) {
        val name = displayName(context, uri)
        val resolver = context.contentResolver
        if (isZip(context, uri)) {
            var text: String? = null
            val names = LinkedHashSet<String>()
            resolver.openInputStream(uri)?.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val leaf = entry.name.substringAfterLast('/')
                            val isChatText = leaf.endsWith(".txt", ignoreCase = true)
                            if (isChatText && (text == null || leaf.equals("_chat.txt", ignoreCase = true))) {
                                text = decode(zip.readLimited(MAX_TEXT_BYTES))
                            } else {
                                names += leaf
                            }
                        }
                        entry = zip.nextEntry
                    }
                }
            } ?: throw IOException("Could not open the file.")
            val chatText = text ?: throw IOException("There is no chat text file inside this zip.")
            ChatSource(uri, name, true, chatText, WhatsAppExportParser.parse(chatText, forcedOrder), names)
        } else {
            val bytes = resolver.openInputStream(uri)?.use { it.readLimited(MAX_TEXT_BYTES) }
                ?: throw IOException("Could not open the file.")
            val chatText = decode(bytes)
            ChatSource(uri, name, false, chatText, WhatsAppExportParser.parse(chatText, forcedOrder), emptySet())
        }
    }

    private fun safeLeaf(name: String): String =
        name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "file" }

    /** Copies the wanted entries of a zip into private storage. Returns file name inside the zip -> stored file. */
    private fun extractNamed(context: Context, zipUri: Uri, wanted: Set<String>, dir: File): Map<String, File> {
        if (wanted.isEmpty()) return emptyMap()
        dir.mkdirs()
        val stored = HashMap<String, File>()
        context.contentResolver.openInputStream(zipUri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zip ->
                var entry: ZipEntry? = zip.nextEntry
                while (entry != null) {
                    val leaf = entry.name.substringAfterLast('/')
                    if (!entry.isDirectory && leaf in wanted && leaf !in stored) {
                        val target = File(dir, "${UUID.randomUUID().toString().take(8)}-${safeLeaf(leaf)}")
                        target.outputStream().use { out -> zip.copyTo(out) }
                        stored[leaf] = target
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return stored
    }

    /**
     * Imports by appending only. Existing chat rows are never deleted by a TXT/ZIP import.
     * Messages already present with the same timestamp, direction, kind and content are skipped,
     * so importing an overlapping or identical export cannot erase or duplicate the conversation.
     */
    suspend fun importInto(
        context: Context,
        database: WhatsuppDatabase,
        contactId: String,
        source: ChatSource,
        options: ImportOptions,
        parsed: ParsedExport = source.parsed,
    ): ImportResult = withContext(Dispatchers.IO) {
        val wanted = parsed.messages.mapNotNull { it.attachmentName }.filter { it in source.mediaNames }.toSet()
        val files = if (source.isZip) {
            extractNamed(context, source.uri, wanted, File(context.filesDir, "$MEDIA_DIR/$contactId"))
        } else emptyMap()
        val rawPlan = ImportPlanner.plan(parsed, contactId, options) { name ->
            files[name]?.let { Uri.fromFile(it).toString() }
        }
        // Voice notes that came with their sound file but without a "<Duration>" tag: read the length from the file.
        val plan = rawPlan.copy(messages = rawPlan.messages.map { withMediaShape(context, withVoiceLength(context, it)) })
        if (plan.messages.isEmpty()) {
            return@withContext ImportResult(0, plan.skippedOmittedMedia, plan.skippedEmpty, plan.attachedMedia, parsed.systemLines)
        }

        val existing = database.messageDao().listForContact(contactId)
        // Fingerprint -> id of the message that already has it, so replies to a skipped duplicate can point at the old one.
        val knownIds = HashMap<String, String>()
        for (e in existing) knownIds.putIfAbsent(messageFingerprint(e), e.id)
        val remapped = HashMap<String, String>()
        val fresh = ArrayList<MessageEntity>()
        for (m in plan.messages) {
            val key = messageFingerprint(m)
            val old = knownIds[key]
            if (old != null) {
                remapped[m.id] = old
            } else {
                knownIds[key] = m.id
                fresh += m
            }
        }
        val additions = fresh.map { m -> m.replyToId?.let { r -> remapped[r] }?.let { m.copy(replyToId = it) } ?: m }
        if (additions.isEmpty()) {
            return@withContext ImportResult(0, plan.skippedOmittedMedia, plan.skippedEmpty, 0, parsed.systemLines)
        }

        // Keep a recoverable snapshot and append the new batch in a single database transaction.
        saveLocalBackup(context, database)
        database.withTransaction {
            database.importHistoryDao().clearRedoHistory()
            database.messageDao().insertAll(additions)
            database.importHistoryDao().insert(
                ImportHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    contactId = contactId,
                    sourceName = source.fileName ?: source.titleName ?: "Imported chat",
                    replaceExisting = false,
                    previousMessagesJson = ChatBackupCodec.encode(emptyList(), emptyList(), emptyMap()),
                    importedMessagesJson = ChatBackupCodec.encode(emptyList(), additions, emptyMap())
                )
            )
            database.importHistoryDao().trimHistory()
        }
        ChatLocalBackupScheduler.schedule(context, database)
        ImportResult(additions.size, plan.skippedOmittedMedia, plan.skippedEmpty, plan.attachedMedia, parsed.systemLines)
    }

    private fun messageFingerprint(message: MessageEntity): String = listOf(
        message.timestamp.toString(),
        if (message.outgoing) "out" else "in",
        message.kind,
        message.body,
        message.attachmentUri.orEmpty(),
        message.extra
    ).joinToString("\u001F")

    /** A voice note with a sound file but no known length gets the length of that file (the played flag is kept). */
    private fun withVoiceLength(context: Context, message: MessageEntity): MessageEntity {
        if (message.kind != "AUDIO") return message
        val uri = message.attachmentUri ?: return message
        val info = VoiceInfo.decode(message.extra)
        if (info.seconds > 0) return message
        val seconds = AudioDuration.read(context, Uri.parse(uri)) ?: return message
        return message.copy(extra = info.copy(seconds = seconds).encode())
    }

    /** A GIF or sticker that came from a file gets the width/height ratio of that picture, as the bubble needs it. */
    private fun withMediaShape(context: Context, message: MessageEntity): MessageEntity {
        if (message.kind != "GIF" && message.kind != "STICKER") return message
        if (message.extra.isNotBlank()) return message
        val uri = message.attachmentUri ?: return message
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (_: Exception) {
            return message
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return message
        val ratio = (bounds.outWidth.toFloat() / bounds.outHeight).coerceIn(0.55f, 2.2f)
        return message.copy(extra = String.format(Locale.US, "%.3f", ratio))
    }

    suspend fun undoLastImport(context: Context, database: WhatsuppDatabase): ImportHistoryActionResult = withContext(Dispatchers.IO) {
        val result = database.withTransaction {
            val history = database.importHistoryDao().latestApplied()
                ?: throw IllegalStateException("There is no import to undo.")
            val imported = ChatBackupCodec.decode(history.importedMessagesJson).messages
            val previous = ChatBackupCodec.decode(history.previousMessagesJson).messages
            if (imported.isNotEmpty()) database.messageDao().deleteByIds(imported.map { it.id })
            if (history.replaceExisting && previous.isNotEmpty()) database.messageDao().insertAll(previous)
            database.importHistoryDao().markUndone(history.id)
            ImportHistoryActionResult(history.contactId, history.sourceName, imported.size)
        }
        ChatLocalBackupScheduler.schedule(context, database)
        result
    }

    suspend fun redoLastImport(context: Context, database: WhatsuppDatabase): ImportHistoryActionResult = withContext(Dispatchers.IO) {
        val result = database.withTransaction {
            val history = database.importHistoryDao().earliestUndone()
                ?: throw IllegalStateException("There is no import to redo.")
            val imported = ChatBackupCodec.decode(history.importedMessagesJson).messages
            val previous = ChatBackupCodec.decode(history.previousMessagesJson).messages
            if (history.replaceExisting && previous.isNotEmpty()) database.messageDao().deleteByIds(previous.map { it.id })
            if (imported.isNotEmpty()) database.messageDao().insertAll(imported)
            database.importHistoryDao().markApplied(history.id)
            ImportHistoryActionResult(history.contactId, history.sourceName, imported.size)
        }
        ChatLocalBackupScheduler.schedule(context, database)
        result
    }

    // ---------------------------------------------------------------- export

    private class MediaItem(val message: MessageEntity, val uri: Uri, val entryName: String)

    private fun canRead(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (_: Exception) {
        false
    }

    private fun extensionFor(context: Context, message: MessageEntity, uri: Uri): String {
        val fromName = (if (message.kind == "FILE") message.body else uri.lastPathSegment.orEmpty())
            .substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (fromName.length in 1..5 && fromName.all { it.isLetterOrDigit() }) return fromName
        val mime = try { context.contentResolver.getType(uri) } catch (_: Exception) { null }
        MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.let { return it }
        return when (message.kind) {
            "IMAGE" -> "jpg"
            "VIDEO" -> "mp4"
            "AUDIO" -> "m4a"
            "STICKER" -> "webp"
            "GIF" -> "gif"
            else -> "bin"
        }
    }

    private fun mediaItems(context: Context, messages: List<MessageEntity>, backupStyle: Boolean): List<MediaItem> {
        val day = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH)
        val counters = HashMap<String, Int>()
        val items = ArrayList<MediaItem>()
        for (m in messages) {
            if (m.isDeleted || m.kind == "TEXT") continue
            val uri = m.attachmentUri?.let { Uri.parse(it) } ?: continue
            if (!canRead(context, uri)) continue
            val ext = extensionFor(context, m, uri)
            val name = if (backupStyle) {
                "media/${m.id}.$ext"
            } else {
                val prefix = when (m.kind) { "IMAGE" -> "IMG"; "VIDEO" -> "VID"; "AUDIO" -> "PTT"; "STICKER" -> "STK"; "GIF" -> "GIF"; else -> "DOC" }
                val d = day.format(Date(m.timestamp))
                val key = "$prefix-$d"
                val n = (counters[key] ?: 0) + 1
                counters[key] = n
                "$prefix-$d-WA${n.toString().padStart(4, '0')}.$ext"
            }
            items += MediaItem(m, uri, name)
        }
        return items
    }

    private fun ZipOutputStream.putFile(context: Context, name: String, uri: Uri) {
        putNextEntry(ZipEntry(name))
        context.contentResolver.openInputStream(uri)?.use { it.copyTo(this) }
        closeEntry()
    }

    private fun ZipOutputStream.putText(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    /** Suggested file name for [exportChat]. */
    fun exportFileName(contact: ContactEntity, format: ExportFormat): String = when (format) {
        ExportFormat.TEXT -> ChatTextExporter.fileName(contact.name, "txt")
        ExportFormat.ZIP_WITH_MEDIA -> ChatTextExporter.fileName(contact.name, "zip")
        ExportFormat.BACKUP -> "Whatsupp backup ${contact.name.replace(Regex("[^A-Za-z0-9 _-]"), "_")}.zip"
    }

    suspend fun exportChat(
        context: Context,
        database: WhatsuppDatabase,
        contact: ContactEntity,
        target: Uri,
        format: ExportFormat,
        myName: String = "You",
    ) = withContext(Dispatchers.IO) {
        val messages = database.messageDao().listForContact(contact.id)
        val out: OutputStream = context.contentResolver.openOutputStream(target, "wt")
            ?: throw IOException("Could not write the file.")
        out.use { raw ->
            when (format) {
                ExportFormat.TEXT -> raw.write(ChatTextExporter.toText(messages, myName, contact.name).toByteArray(Charsets.UTF_8))
                ExportFormat.ZIP_WITH_MEDIA -> {
                    val items = mediaItems(context, messages, backupStyle = false)
                    val names = items.associate { it.message.id to it.entryName }
                    ZipOutputStream(raw).use { zip ->
                        zip.putText(
                            ChatTextExporter.fileName(contact.name, "txt"),
                            ChatTextExporter.toText(messages, myName, contact.name) { names[it.id] }
                        )
                        items.forEach { zip.putFile(context, it.entryName, it.uri) }
                    }
                }
                ExportFormat.BACKUP -> writeBackup(context, raw, listOf(contact), messages)
            }
        }
    }

    suspend fun exportBackup(context: Context, database: WhatsuppDatabase, target: Uri) = withContext(Dispatchers.IO) {
        val contacts = database.contactDao().listAll()
        val messages = database.messageDao().listAll()
        val out = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException("Could not write the file.")
        out.use { writeBackup(context, it, contacts, messages) }
    }

    private fun writeBackup(context: Context, raw: OutputStream, contacts: List<ContactEntity>, messages: List<MessageEntity>) {
        val items = mediaItems(context, messages, backupStyle = true)
        val entries = LinkedHashMap<String, String>()
        items.forEach { entries["m:${it.message.id}"] = it.entryName }
        val avatars = ArrayList<Pair<String, Uri>>()
        for (c in contacts) {
            val uri = c.avatarUri?.let { Uri.parse(it) } ?: continue
            if (!canRead(context, uri)) continue
            val entry = "avatars/${c.id}.jpg"
            entries["a:${c.id}"] = entry
            avatars += entry to uri
        }
        ZipOutputStream(raw).use { zip ->
            zip.putText(ChatBackupCodec.JSON_NAME, ChatBackupCodec.encode(contacts, messages, entries))
            items.forEach { zip.putFile(context, it.entryName, it.uri) }
            avatars.forEach { (entry, uri) -> zip.putFile(context, entry, uri) }
        }
    }

    /** Returns whether an automatic, on-device backup exists. */
    fun hasLocalBackup(context: Context, previous: Boolean = false): Boolean =
        File(context.filesDir, "$LOCAL_BACKUP_DIR/${if (previous) "whatsupp-previous.zip" else "whatsupp-latest.zip"}").isFile

    /** Writes a rolling local backup (latest + previous) including readable media and avatar files. */
    suspend fun saveLocalBackup(context: Context, database: WhatsuppDatabase): File = withContext(Dispatchers.IO) {
        localBackupMutex.withLock {
            val contactsAndMessages = database.withTransaction {
                database.contactDao().listAll() to database.messageDao().listAll()
            }
            val dir = File(context.filesDir, LOCAL_BACKUP_DIR).apply { mkdirs() }
            val latest = File(dir, "whatsupp-latest.zip")
            val previous = File(dir, "whatsupp-previous.zip")
            val staged = File(dir, "whatsupp-staged-${UUID.randomUUID()}.zip")
            try {
                FileOutputStream(staged).use { writeBackup(context, it, contactsAndMessages.first, contactsAndMessages.second) }
                if (latest.exists()) latest.copyTo(previous, overwrite = true)
                if (latest.exists() && !latest.delete()) throw IOException("Could not rotate the previous local backup.")
                if (!staged.renameTo(latest)) {
                    staged.copyTo(latest, overwrite = true)
                    staged.delete()
                }
                latest
            } finally {
                if (staged.exists()) staged.delete()
            }
        }
    }

    /** Restores an automatic local snapshot; a temporary copy prevents rotation from overwriting the source. */
    suspend fun restoreLocalBackup(context: Context, database: WhatsuppDatabase, previous: Boolean = false): RestoreResult {
        val saved = File(context.filesDir, "$LOCAL_BACKUP_DIR/${if (previous) "whatsupp-previous.zip" else "whatsupp-latest.zip"}")
        if (!saved.isFile) throw IOException("The requested local backup does not exist.")
        val staged = File(context.cacheDir, "whatsupp-restore-${UUID.randomUUID()}.zip")
        return try {
            saved.copyTo(staged, overwrite = true)
            restoreBackup(context, database, Uri.fromFile(staged))
        } finally {
            staged.delete()
        }
    }
    /** Reads a backup made by [exportBackup] / the single-chat backup and merges it into the database. */
    suspend fun restoreBackup(context: Context, database: WhatsuppDatabase, source: Uri): RestoreResult = withContext(Dispatchers.IO) {
        if (!isZip(context, source)) throw IllegalArgumentException("This file is not a Whatsupp backup.")
        var json: String? = null
        val extracted = HashMap<String, File>()
        val dir = File(context.filesDir, "$RESTORED_DIR/${UUID.randomUUID().toString().take(8)}")
        dir.mkdirs()
        context.contentResolver.openInputStream(source)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zip ->
                var entry: ZipEntry? = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        if (entry.name == ChatBackupCodec.JSON_NAME) {
                            json = zip.readLimited(MAX_TEXT_BYTES).toString(Charsets.UTF_8)
                        } else if (entry.name.startsWith("media/") || entry.name.startsWith("avatars/")) {
                            val target = File(dir, "${extracted.size}-${safeLeaf(entry.name)}")
                            target.outputStream().use { out -> zip.copyTo(out) }
                            extracted[entry.name] = target
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        } ?: throw IOException("Could not open the file.")
        val data = ChatBackupCodec.decode(json ?: throw IllegalArgumentException("This file is not a Whatsupp backup."))
        val contacts = data.contacts.map { c ->
            val file = data.entries["a:${c.id}"]?.let { extracted[it] }
            if (file != null) c.copy(avatarUri = Uri.fromFile(file).toString()) else c
        }
        val messages = data.messages.map { m ->
            val file = data.entries["m:${m.id}"]?.let { extracted[it] }
            if (file != null) m.copy(attachmentUri = Uri.fromFile(file).toString()) else m
        }
        // Keep the current device state recoverable before merging a restored archive.
        saveLocalBackup(context, database)
        database.withTransaction {
            contacts.forEach { database.contactDao().upsert(it) }
            database.messageDao().insertAll(messages)
        }
        ChatLocalBackupScheduler.schedule(context, database)
        RestoreResult(contacts.size, messages.size)
    }
}
