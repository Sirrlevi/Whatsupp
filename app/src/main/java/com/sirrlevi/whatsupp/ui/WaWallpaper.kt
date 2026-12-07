package com.sirrlevi.whatsupp.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A chosen chat wallpaper is normally dimmed so the bubbles stay readable on bright photos. WhatsApp's own dark
 * wallpaper is already almost black, so dimming it a second time would wipe its pattern out. This is true when the
 * picture is that dark (even its brightest 1 % of pixels is dark), and such a picture is then shown exactly as it is.
 */
@Composable
internal fun rememberWallpaperIsAlreadyDark(uri: String?): Boolean {
    val context = LocalContext.current
    val alreadyDark by produceState(initialValue = false, key1 = uri) {
        value = false
        if (!uri.isNullOrBlank()) {
            value = withContext(Dispatchers.IO) {
                runCatching { wallpaperIsAlreadyDark(context, Uri.parse(uri)) }.getOrDefault(false)
            }
        }
    }
    return alreadyDark
}

/** Highest luminance (0..255) that the brightest 1 % of a picture may reach to count as "already dark". */
private const val DARK_WALLPAPER_PEAK = 48

private fun wallpaperIsAlreadyDark(context: Context, uri: Uri): Boolean {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 128 && bounds.outHeight / (sample * 2) >= 128) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return false
    try {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val histogram = IntArray(256)
        for (pixel in pixels) {
            val red = (pixel shr 16) and 0xFF
            val green = (pixel shr 8) and 0xFF
            val blue = pixel and 0xFF
            histogram[(red * 77 + green * 151 + blue * 28) shr 8]++
        }
        val target = (pixels.size * 0.99).toInt()
        var seen = 0
        var level = 0
        while (level < 255) {
            seen += histogram[level]
            if (seen >= target) break
            level++
        }
        return level <= DARK_WALLPAPER_PEAK
    } finally {
        bitmap.recycle()
    }
}
