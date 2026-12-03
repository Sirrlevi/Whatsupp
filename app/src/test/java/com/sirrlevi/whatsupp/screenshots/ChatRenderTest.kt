package com.sirrlevi.whatsupp.screenshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.sirrlevi.whatsupp.ui.LocalWaPalette
import com.sirrlevi.whatsupp.ui.WaBubble
import com.sirrlevi.whatsupp.ui.WaChatItem
import com.sirrlevi.whatsupp.ui.WaChatScaffold
import com.sirrlevi.whatsupp.ui.WaDensityRoot
import com.sirrlevi.whatsupp.ui.WaDoodleWallpaper
import com.sirrlevi.whatsupp.ui.WaInputBar
import com.sirrlevi.whatsupp.ui.WaMessageList
import com.sirrlevi.whatsupp.ui.WaPalettes
import com.sirrlevi.whatsupp.ui.WaQuote
import com.sirrlevi.whatsupp.ui.WaScrollFab
import com.sirrlevi.whatsupp.ui.WaTopBar
import com.sirrlevi.whatsupp.ui.px
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the chat screen with made-up sample text into a 1080 x 2408 picture (the size of the reference phone), so the
 * layout can be compared with the reference screenshots. Only runs in the screenshots workflow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w270dp-h602dp-640dpi")
class ChatRenderTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun dump(v: View, depth: Int) {
        println("VIEW " + "  ".repeat(depth) + v.javaClass.name + " " + v.width + "x" + v.height + " attached=" + v.isAttachedToWindow)
        if (v is ViewGroup) for (i in 0 until v.childCount) dump(v.getChildAt(i), depth + 1)
    }

    /** Compose's test rule switches drawing off; turn it back on for every Compose view so a plain draw() paints it. */
    private fun enableDrawing(v: View) {
        if (v.javaClass.name.startsWith("androidx.compose.ui.platform.AndroidComposeView")) {
            try {
                val setter = v.javaClass.methods.firstOrNull { it.name == "setDrawingEnabled" && it.parameterTypes.size == 1 }
                setter?.invoke(v, true)
                println("DRAWING setter=" + (setter != null))
            } catch (e: Throwable) {
                println("DRAWING failed " + e)
            }
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) enableDrawing(v.getChildAt(i))
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        // Drive the clock by hand: nothing may wait for "idle", so an endless animation cannot hang the test.
        rule.mainClock.autoAdvance = false
        rule.setContent {
            WaDensityRoot {
                CompositionLocalProvider(LocalWaPalette provides WaPalettes.Dark) { content() }
            }
        }
        repeat(8) { rule.mainClock.advanceTimeByFrame() }
        rule.mainClock.advanceTimeBy(400)

        // Compose's own captureToImage() waits for a frame that never comes while the test thread is the main
        // thread, so paint the window into a bitmap directly.
        val decor = rule.activity.window.decorView
        println("DECOR " + decor.width + "x" + decor.height)
        dump(decor, 0)
        if (decor.width != WIDTH || decor.height != HEIGHT) {
            decor.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY)
            )
            decor.layout(0, 0, WIDTH, HEIGHT)
        }
        enableDrawing(decor)
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))
        val dir = File(System.getProperty("user.dir"), "build/ui-renders").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("RENDERED $name ${bitmap.width}x${bitmap.height}")
    }

    private fun msg(
        id: String,
        outgoing: Boolean,
        text: String,
        time: String,
        gap: Float,
        tail: Boolean,
        status: String = "READ",
        quote: WaQuote? = null,
        reactions: List<String> = emptyList(),
        edited: Boolean = false
    ) = WaChatItem.Msg(
        WaBubble(id, outgoing, text, "TEXT", null, time, status, edited, reactions, quote, tail, gap)
    )

    private val longText =
        "I was thinking we could try the new place near the station. They have a nice rooftop and the food " +
            "is supposed to be really good, but we should book a table first."

    private val items = listOf(
        WaChatItem.Day("Today"),
        msg("1", false, "Hey, are you free this evening?", "6:41 PM", 27.5f, true),
        msg("2", true, "Yes, after seven works for me", "6:42 PM", 27.5f, true),
        msg("3", true, "Where should we meet?", "6:42 PM", 4f, false, status = "DELIVERED"),
        msg("4", false, longText, "6:44 PM", 27.5f, true),
        msg("5", true, "Sounds perfect, I will call them now", "6:45 PM", 27.5f, true, quote = WaQuote("Sam", false, longText)),
        msg("6", false, "Great, see you there", "6:46 PM", 27.5f, true, reactions = listOf("👍")),
        msg("7", true, "Ok", "6:47 PM", 27.5f, true, status = "SENT"),
        msg("8", true, "Running ten minutes late, sorry about that. Start without me if you are hungry", "6:58 PM", 4f, false, edited = true)
    )

    @Test
    fun a_plainBox() {
        render("a_plain") { Box(Modifier.fillMaxSize().background(Color(0xFF030708))) }
    }

    @Test
    fun b_wallpaper() {
        render("b_wallpaper") { WaDoodleWallpaper(Modifier.fillMaxSize()) }
    }

    @Test
    fun c_topBar() {
        render("c_topbar") {
            Box(Modifier.fillMaxSize().background(Color(0xFF030708))) { sampleTopBar() }
        }
    }

    @Test
    fun d_inputBar() {
        render("d_inputbar") {
            Box(Modifier.fillMaxSize().background(Color(0xFF030708))) {
                Box(Modifier.align(Alignment.BottomStart)) { WaInputBar("", {}, {}, {}, {}, {}) }
            }
        }
    }

    @Test
    fun e_messages() {
        render("e_messages") {
            Box(Modifier.fillMaxSize().background(Color(0xFF030708))) {
                WaMessageList(items, rememberLazyListState(), {}, Modifier.fillMaxSize())
            }
        }
    }

    @Test
    fun f_chatScreenDark() {
        render("chat_dark") {
            WaChatScaffold(
                topInset = Modifier.height(87.px),
                bottomInset = Modifier,
                topBar = { sampleTopBar() },
                list = { mod -> WaMessageList(items, rememberLazyListState(), {}, mod) },
                inputBar = { WaInputBar("", {}, {}, {}, {}, {}) },
                overlay = {
                    WaScrollFab(
                        2, {},
                        Modifier.align(Alignment.BottomEnd).padding(end = 33.25f.px, bottom = 51.75f.px)
                    )
                }
            )
        }
    }

    private fun special(
        id: String, outgoing: Boolean, kind: String, extra: String, time: String, gap: Float, tail: Boolean,
        status: String = "READ", quote: WaQuote? = null, reactions: List<String> = emptyList(),
    ) = WaChatItem.Msg(
        WaBubble(id, outgoing, "", kind, null, time, status, false, reactions, quote, tail, gap, extra)
    )

    /** Encryption notice, call cards, voice notes and swipe replies, like the sample screenshots. */
    private val specialItems = listOf(
        WaChatItem.Day("Today"),
        WaChatItem.Notice(
            "n1", com.sirrlevi.whatsupp.chat.NoticeInfo.ENCRYPTION_TEXT, com.sirrlevi.whatsupp.chat.NoticeInfo.ENCRYPTION, 40f
        ),
        msg("1", false, "Kal milte hain?", "6:41 PM", 27.5f, true),
        msg("2", true, "Haan pakka, 7 baje", "6:42 PM", 27.5f, true, quote = WaQuote("Sam Taylor", false, "Kal milte hain?"), reactions = listOf("👍")),
        msg("3", false, "Theek hai", "6:43 PM", 27.5f, true, quote = WaQuote("You", true, "Haan pakka, 7 baje")),
        special("4", true, "CALL", "VOICE|ANSWERED|185", "6:44 PM", 27.5f, true),
        special("5", false, "CALL", "VIDEO|MISSED|0", "6:50 PM", 27.5f, true),
        special("6", false, "CALL", "VOICE|SILENCED|0", "6:51 PM", 27.5f, true),
        special("7", true, "AUDIO", "42|1", "6:52 PM", 27.5f, true),
        special("8", false, "AUDIO", "75|0", "6:53 PM", 27.5f, true),
    )

    @Test
    fun g_callsVoiceAndReplies() {
        render("chat_calls_voice_replies") {
            WaChatScaffold(
                topInset = Modifier.height(87.px),
                bottomInset = Modifier,
                topBar = { sampleTopBar() },
                list = { mod -> WaMessageList(specialItems, rememberLazyListState(), {}, mod) },
                inputBar = { WaInputBar("", {}, {}, {}, {}, {}) },
                overlay = {}
            )
        }
    }

    private fun media(id: String, outgoing: Boolean, kind: String, text: String, time: String, gap: Float) = WaChatItem.Msg(
        WaBubble(id, outgoing, text, kind, null, time, "READ", false, emptyList(), null, true, gap)
    )

    private val mediaItems = listOf(
        WaChatItem.Day("November 24, 2026"),
        msg("1", false, "This message was deleted", "6:41 PM", 27.5f, true),
        msg("2", true, "You deleted this message", "6:42 PM", 27.5f, true),
        msg("3", true, "😂", "6:43 PM", 27.5f, true),
        msg("3b", true, "🗿😭", "6:43 PM", 4f, true),
        msg("3c", false, "😭", "6:43 PM", 27.5f, true),
        media("4", false, "STICKER", "", "6:44 PM", 27.5f),
        media("5", true, "IMAGE", "", "6:45 PM", 27.5f),
        media("6", false, "IMAGE", "Look at this", "6:46 PM", 27.5f),
        WaChatItem.Day("November 25, 2026"),
        msg("7", false, "Good morning", "9:01 AM", 27.5f, true),
    )

    @Test
    fun h_deletedStickerMedia() {
        render("chat_deleted_sticker_media") {
            WaChatScaffold(
                topInset = Modifier.height(87.px),
                bottomInset = Modifier,
                topBar = { sampleTopBar() },
                list = { mod -> WaMessageList(mediaItems, rememberLazyListState(), {}, mod) },
                inputBar = { WaInputBar("", {}, {}, {}, {}, {}) },
                overlay = {}
            )
        }
    }

    @Composable
    private fun sampleTopBar() {
        WaTopBar(
            name = "Sam Taylor",
            subtitle = null,
            onBack = {}, onProfile = {}, onVideo = {}, onCall = {}, onMore = {},
            avatar = { mod -> Box(mod.background(Color(0xFF5B6B73))) }
        )
    }

    private companion object {
        const val WIDTH = 1080
        const val HEIGHT = 2408
    }
}
