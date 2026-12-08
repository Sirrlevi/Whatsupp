package com.sirrlevi.whatsupp.screenshots

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import com.sirrlevi.whatsupp.ui.WhatsAppEmojiAssets
import com.sirrlevi.whatsupp.ui.findEmojiSpans
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Prints measurements of the packaged emoji artwork (sizes, where the picture sits inside its square, mean colour)
 * so the reaction badge can be calibrated against the reference screenshots. Numbers only; no artwork is written.
 * Only runs in the screenshots workflow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class EmojiProbeTest {
    private fun hex(text: String) = text.codePoints().toArray().joinToString("_") { Integer.toHexString(it) }

    @Test
    fun printArtworkFacts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = WhatsAppEmojiAssets.loadCatalog(context)
        println("PROBE catalogue size=" + catalog.size)
        catalog.filter { it.unicode.codePointAt(0) == 0x2764 }.forEach {
            println("PROBE entry " + hex(it.unicode) + " asset=" + it.asset + " group=" + it.group + " name=" + it.name)
        }
        val index = WhatsAppEmojiAssets.indexCatalog(catalog)
        val samples = listOf(
            "❤️", "❤", "👍", "😢", "😭", "🗿",
            "😑", "😂", "🔥"
        )
        for (sample in samples) {
            val spans = findEmojiSpans(sample, index)
            if (spans.isEmpty()) {
                println("PROBE " + hex(sample) + " no artwork")
                continue
            }
            for (span in spans) {
                val image = WhatsAppEmojiAssets.loadImage(context, span.asset)
                if (image == null) {
                    println("PROBE " + hex(sample) + " asset=" + span.asset + " could not be decoded")
                    continue
                }
                val bitmap = image.asAndroidBitmap()
                val w = bitmap.width
                val h = bitmap.height
                val px = IntArray(w * h)
                bitmap.getPixels(px, 0, w, 0, 0, w, h)
                var left = w; var right = -1; var top = h; var bottom = -1
                var r = 0L; var g = 0L; var b = 0L; var n = 0L
                for (y in 0 until h) for (x in 0 until w) {
                    val c = px[y * w + x]
                    val a = c ushr 24
                    if (a > 24) {
                        if (x < left) left = x
                        if (x > right) right = x
                        if (y < top) top = y
                        if (y > bottom) bottom = y
                    }
                    if (a > 200) {
                        r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                    }
                }
                println(
                    "PROBE " + hex(sample) + " span=" + span.start + ".." + span.end + " asset=" + span.asset +
                        " size=" + w + "x" + h + " opaqueBox=x" + left + ".." + right + " y" + top + ".." + bottom +
                        " meanRGB=" + (if (n > 0) "" + (r / n) + "," + (g / n) + "," + (b / n) else "none")
                )
            }
        }
    }
}
