package com.sirrlevi.whatsupp.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Color
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Creates a transparent PNG cutout on-device. The selected photo is never uploaded by this class.
 * Google Play services may need to download the subject-segmentation model the first time this runs.
 */
internal object StickerCutoutMaker {
    suspend fun create(context: Context, photo: Uri): File = withContext(Dispatchers.IO) {
        val input = InputImage.fromFilePath(context, photo)
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            val result = Tasks.await(segmenter.process(input), 90, TimeUnit.SECONDS)
            val foreground = result.foregroundBitmap
                ?: throw IOException("No cutout was found. Try a clearer photo with one main subject.")
            val sticker = addWhiteOutline(cropTransparentEdges(foreground))
            val directory = File(context.filesDir, "stickers").apply { mkdirs() }
            val output = File(directory, "cutout_${System.currentTimeMillis()}.png")
            FileOutputStream(output).use { stream ->
                if (!sticker.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IOException("Could not save this sticker.")
                }
            }
            sticker.recycle()
            output
        } finally {
            segmenter.close()
        }
    }

    private fun cropTransparentEdges(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (Color.alpha(pixels[row + x]) > 18) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < left || bottom < top) {
            throw IOException("The cutout model did not detect a foreground subject. Try another image.")
        }
        val pad = 10
        left = (left - pad).coerceAtLeast(0)
        top = (top - pad).coerceAtLeast(0)
        right = (right + pad).coerceAtMost(width - 1)
        bottom = (bottom + pad).coerceAtMost(height - 1)
        val cropped = Bitmap.createBitmap(source, left, top, right - left + 1, bottom - top + 1)
        val maxDimension = maxOf(cropped.width, cropped.height)
        if (maxDimension <= 640) return cropped
        val scale = 640f / maxDimension.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            cropped,
            (cropped.width * scale).toInt().coerceAtLeast(1),
            (cropped.height * scale).toInt().coerceAtLeast(1),
            true
        )
        cropped.recycle()
        return scaled
    }

    private fun addWhiteOutline(source: Bitmap): Bitmap {
        val padding = 16
        val offsets = IntArray(2)
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(6f, BlurMaskFilter.Blur.SOLID)
        }
        val alpha = source.extractAlpha(outlinePaint, offsets)
        val output = Bitmap.createBitmap(
            source.width + padding * 2,
            source.height + padding * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawBitmap(alpha, (padding + offsets[0]).toFloat(), (padding + offsets[1]).toFloat(), whitePaint)
        canvas.drawBitmap(source, padding.toFloat(), padding.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        alpha.recycle()
        source.recycle()
        return output
    }
}
