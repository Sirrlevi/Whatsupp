package com.sirrlevi.whatsupp

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sirrlevi.whatsupp.ui.WhatsAppEmojiAssets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WhatsAppEmojiAssetsTest {
    @Test
    fun fullEmojiCatalogueAndArtworkArePackaged() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val emojis = WhatsAppEmojiAssets.loadCatalog(context)

        assertTrue("Expected the complete emoji 17 catalogue", emojis.size >= 3_500)
        assertTrue("Missing the grinning face emoji", emojis.any { it.unicode == "😀" })
        assertTrue("Missing skin-tone emoji variants", emojis.any { it.unicode == "👋🏽" })
        assertTrue("Missing a recent multi-person emoji sequence", emojis.any { it.unicode == "🧑‍🚀" })

        val image = emojis.firstOrNull { it.unicode == "😀" }
        assertNotNull("Grinning face artwork was not packaged", image)
        assertNotNull("Grinning face artwork could not be decoded", image?.let { WhatsAppEmojiAssets.loadImage(context, it.asset) })
    }
}
