package com.sirrlevi.whatsupp.importer

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

/** Length of an audio file in whole seconds, or null when Android cannot read it. */
internal object AudioDuration {
    fun read(context: Context, uri: Uri): Int? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val millis = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            millis?.let { ((it + 500L) / 1000L).toInt() }?.takeIf { it > 0 }
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) { }
        }
    }
}
