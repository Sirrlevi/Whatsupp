package com.sirrlevi.whatsupp.importer

import android.content.Context
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Debounces frequent local edits so backups are refreshed without writing a zip for every keystroke. */
object ChatLocalBackupScheduler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pending: Job? = null

    @Synchronized
    fun ensure(context: Context, database: WhatsuppDatabase) {
        if (!ChatTransfer.hasLocalBackup(context)) schedule(context, database)
    }

    @Synchronized
    fun schedule(context: Context, database: WhatsuppDatabase) {
        val appContext = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            delay(1_800)
            runCatching { ChatTransfer.saveLocalBackup(appContext, database) }
        }
    }
}
