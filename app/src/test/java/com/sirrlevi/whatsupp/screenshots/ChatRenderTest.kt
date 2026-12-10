package com.sirrlevi.whatsupp.screenshots

import android.content.Context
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
import androidx.test.core.app.ApplicationProvider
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
import com.sirrlevi.whatsupp.ui.WhatsAppEmojiAssets
import com.sirrlevi.whatsupp.ui.findEmojiSpans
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

    /**
     * Reads the emoji catalogue and decodes the artwork the scenes use before anything is drawn. On a phone the
     * catalogue is read when the app starts; without this the first frame of a test would show system emoji.
     */
    private fun preloadEmoji() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = WhatsAppEmojiAssets.loadCatalog(context)
        val index = WhatsAppEmojiAssets.indexCatalog(catalog)
        val used = "\u2764\uFE0F\u2764\uD83D\uDC4D\uD83D\uDE22\uD83D\uDE2D\uD83D\uDDFF\uD83D\uDE11\uD83D\uDE02" +
            "\uD83D\uDD25\uD83E\uDD79"
        val spans = findEmojiSpans(used, index)
        println("EMOJI preload: catalogue=" + catalog.size + " artwork=" + spans.size)
        spans.forEach { WhatsAppEmojiAssets.loadImage(context, it.asset) }
    }

    private fun render(name: String, content: @Composable () -> Unit) {
        preloadEmoji()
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
        msg("1", false, "Hey, are you free this evening?", "6:41 PM", 30f, true),
        msg("2", true, "Yes, after seven works for me", "6:42 PM", 30f, true),
        msg("3", true, "Where should we meet?", "6:42 PM", 8f, false, status = "DELIVERED"),
        msg("4", false, longText, "6:44 PM", 30f, true),
        msg("5", true, "Sounds perfect, I will call them now", "6:45 PM", 30f, true, quote = WaQuote("Sam", false, longText)),
        msg("6", false, "Great, see you there", "6:46 PM", 30f, true, reactions = listOf("👍")),
        msg("7", true, "Ok", "6:47 PM", 30f, true, status = "SENT"),
        msg("8", true, "Running ten minutes late, sorry about that. Start without me if you are hungry", "6:58 PM", 8f, false, edited = true)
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
        msg("1", false, "Kal milte hain?", "6:41 PM", 30f, true),
        msg("2", true, "Haan pakka, 7 baje", "6:42 PM", 30f, true, quote = WaQuote("Sam Taylor", false, "Kal milte hain?"), reactions = listOf("👍")),
        msg("3", false, "Theek hai", "6:43 PM", 30f, true, quote = WaQuote("You", true, "Haan pakka, 7 baje")),
        special("4", true, "CALL", "VOICE|ANSWERED|185", "6:44 PM", 30f, true),
        special("5", false, "CALL", "VIDEO|MISSED|0", "6:50 PM", 30f, true),
        special("6", false, "CALL", "VOICE|SILENCED|0", "6:51 PM", 30f, true),
        special("7", true, "AUDIO", "42|1", "6:52 PM", 30f, true),
        special("8", false, "AUDIO", "75|0", "6:53 PM", 30f, true),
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

    private fun mediaFull(
        id: String, outgoing: Boolean, kind: String, text: String, time: String, gap: Float,
        status: String = "READ", quote: WaQuote? = null
    ) = WaChatItem.Msg(WaBubble(id, outgoing, text, kind, null, time, status, false, emptyList(), quote, true, gap))

    private val mediaItems = listOf(
        WaChatItem.Day("November 24, 2026"),
        msg("1", false, "This message was deleted", "6:41 PM", 30f, true),
        msg("2", true, "You deleted this message", "6:42 PM", 30f, true),
        msg("3", true, "😂", "6:43 PM", 30f, true),
        msg("3b", true, "🗿😭", "6:43 PM", 8f, true),
        msg("3c", false, "😭", "6:43 PM", 30f, true),
        media("4", false, "STICKER", "", "6:44 PM", 26.2f),
        media("5", true, "IMAGE", "", "6:45 PM", 37.6f),
        media("6", false, "IMAGE", "Look at this", "6:46 PM", 23.45f),
        WaChatItem.Day("November 25, 2026"),
        msg("7", false, "Good morning", "9:01 AM", 30f, true),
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

    /** Plain list of rows on the flat wallpaper colour, used to measure bubbles against the reference screenshots. */
    private fun replica(name: String, items: List<WaChatItem>) {
        render(name) {
            Box(Modifier.fillMaxSize().background(Color(0xFF030708))) {
                WaMessageList(items, rememberLazyListState(), {}, Modifier.fillMaxSize())
            }
        }
    }

    // Replicas of the sample chat in the reference screenshots (same texts, same order, same row gaps).
    private val you = "You"
    private val pavan = "Pavan Ig"

    @Test
    fun i_replicaOne() {
        replica(
            "replica_1",
            listOf(
                WaChatItem.Day("Today"),
                msg("1", true, "Tu le ekbar ss", "12:33 AM", 30f, true, status = "DELIVERED"),
                msg("2", false, "Kyu", "12:33 AM", 30f, true, quote = WaQuote(you, true, "Tu le ekbar ss")),
                msg(
                    "3", true, "Pehle ss lete the to notification alert aata tha", "12:34 AM", 30f, true,
                    status = "DELIVERED", quote = WaQuote(pavan, false, "Kyu")
                ),
                msg("4", true, "Ab nhi aata", "12:35 AM", 8f, false, status = "DELIVERED"),
                msg("5", false, "\uD83D\uDDFF sudega fir bhi", "12:35 AM", 30f, true)
            )
        )
    }

    @Test
    fun j_replicaTwo() {
        replica(
            "replica_2",
            listOf(
                msg("1", true, "Add gc", "12:30 AM", 30f, true, status = "DELIVERED", quote = WaQuote(pavan, false, "Sud fir")),
                msg("2", false, "Hota toh add krta", "12:32 AM", 30f, true),
                msg("3", true, "Maine ss liya", "12:32 AM", 30f, true, status = "DELIVERED"),
                msg("4", true, "Dikha kya", "12:32 AM", 8f, false, status = "DELIVERED")
            )
        )
    }

    @Test
    fun k_replicaThree() {
        replica(
            "replica_3",
            listOf(
                msg("1", true, "Merse 6 saal hi badi h jyada nhi", "9:36 PM", 30f, true, status = "DELIVERED", reactions = listOf("\u2764\uFE0F")),
                msg("2", false, "Samjh gya", "9:36 PM", 30f, true),
                msg("3", true, "Sabse choti umar ki teacher aayi thi", "9:36 PM", 30f, true, status = "DELIVERED", reactions = listOf("\u2764\uFE0F")),
                msg("4", false, "\uD83D\uDE2D\uD83D\uDE2D\uD83D\uDE2Dwaaah", "9:37 PM", 30f, true, quote = WaQuote(you, true, "Sabse choti umar ki teacher aayi thi")),
                msg("5", false, "Mere clg mein aise lecture hain pr main khud ye sab chat nhi krta", "9:37 PM", 8f, false),
                msg(
                    "6", true, "Sudfir", "9:38 PM", 30f, true, status = "DELIVERED",
                    quote = WaQuote(pavan, false, "Mere clg mein aise lecture hain pr main khud ye sab chat nhi krta")
                )
            )
        )
    }

    @Test
    fun l_replicaFive() {
        replica(
            "replica_5",
            listOf(
                msg("1", true, "Bhikari", "8:01 PM", 30f, true, status = "DELIVERED"),
                msg("2", true, "Wali feelings agyi", "8:01 PM", 8f, false, status = "DELIVERED", reactions = listOf("\u2764\uFE0F")),
                msg("3", false, "Us us", "8:54 PM", 30f, true, quote = WaQuote(you, true, "Wali feelings agyi")),
                msg("4", false, "Main toh coffee pine aaya hu", "8:54 PM", 8f, false),
                msg("5", true, "\uD83D\uDE11\uD83D\uDE11\uD83D\uDE11", "9:05 PM", 30f, true, status = "DELIVERED"),
                msg(
                    "6", true, "Mc", "9:05 PM", 8f, false, status = "DELIVERED", reactions = listOf("\uD83D\uDE22"),
                    quote = WaQuote(pavan, false, "Main toh coffee pine aaya hu")
                )
            )
        )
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

    /** Emoji inside text (start, middle, end, on a wrapped line) and emoji on their own, to check line heights and sizes. */
    @Test
    fun m_replicaEmoji() {
        replica(
            "replica_emoji",
            listOf(
                WaChatItem.Day("Today"),
                msg("1", true, "Kya hua \uD83D\uDE2D", "10:01 PM", 30f, true, status = "DELIVERED"),
                msg("2", false, "Haan \uD83D\uDE2D bol na", "10:01 PM", 30f, true),
                msg("3", false, "Mere clg mein aise lecture hain pr main khud ye sab chat nhi krta \uD83D\uDE2D\uD83D\uDE2D", "10:02 PM", 8f, false),
                msg("4", true, "\uD83D\uDE02 Mere clg mein aise lecture hain pr main khud ye sab chat nhi krta", "10:02 PM", 30f, true, status = "DELIVERED"),
                msg("5", true, "\uD83D\uDD25\uD83D\uDD25", "10:03 PM", 8f, false, status = "DELIVERED"),
                msg("6", false, "\uD83D\uDE2D", "10:03 PM", 30f, true),
                msg("7", false, "ok", "10:03 PM", 30f, true)
            )
        )
    }

    /** Hearts as a reaction (with and without the variation selector), inside a text and on their own. */
    @Test
    fun n_replicaHearts() {
        replica(
            "replica_hearts",
            listOf(
                WaChatItem.Day("Today"),
                msg("1", true, "Pagal \u2764\uFE0F", "10:01 PM", 30f, true, status = "DELIVERED", reactions = listOf("\u2764\uFE0F")),
                msg("2", false, "Hmm \u2764 sach me", "10:02 PM", 30f, true, reactions = listOf("\u2764")),
                msg("3", false, "\u2764\uFE0F", "10:03 PM", 30f, true),
                msg("4", true, "Ok", "10:04 PM", 30f, true, status = "DELIVERED", reactions = listOf("\uD83D\uDC4D")),
                msg("5", false, "Haan", "10:05 PM", 30f, true, reactions = listOf("\uD83D\uDE22"))
            )
        )
    }

    /** A lone emoji (no bubble) between a reacted message and a reply, as in the fifth reference screenshot. */
    @Test
    fun o_replica5Emoji() {
        replica(
            "replica_5b",
            listOf(
                msg("1", true, "Bhikari", "8:01 PM", 30f, true, status = "DELIVERED"),
                msg("2", true, "Wali feelings agyi", "8:01 PM", 8f, false, status = "DELIVERED", reactions = listOf("\u2764\uFE0F")),
                msg("3", true, "\uD83D\uDE22", "8:01 PM", 8f, false, status = "DELIVERED"),
                msg("4", false, "Us us", "8:54 PM", 23.45f, true, quote = WaQuote(you, true, "Wali feelings agyi")),
                msg("5", false, "Main toh coffee pine aaya hu", "8:54 PM", 8f, false)
            )
        )
    }

    /** A photo on the wallpaper after a date chip, then a reply, as in the fourth reference screenshot. */
    @Test
    fun p_replicaPhoto() {
        replica(
            "replica_photo",
            listOf(
                WaChatItem.Day("Today"),
                mediaFull("1", true, "IMAGE", "", "12:29 AM", 37.6f, status = "DELIVERED"),
                msg("2", false, "Sud fir", "12:29 AM", 23.45f, true),
                mediaFull("3", false, "IMAGE", "", "12:33 AM", 37.6f)
            )
        )
    }

    /** A sticker after a text bubble, then a reply, as in the second reference screenshot. */
    @Test
    fun q_replicaSticker() {
        replica(
            "replica_sticker",
            listOf(
                msg("1", false, "Hota toh add krta", "12:32 AM", 30f, true),
                mediaFull("2", false, "STICKER", "", "12:32 AM", 26.2f),
                msg("3", true, "Maine ss liya", "12:32 AM", 23.45f, true, status = "DELIVERED"),
                mediaFull("4", true, "STICKER", "", "12:33 AM", 26.2f, status = "DELIVERED")
            )
        )
    }

    /** A photo that replies to a message sits in a bubble: quote block above, photo centred, plain time below. */
    @Test
    fun r_replicaPhotoReply() {
        replica(
            "replica_photo_reply",
            listOf(
                WaChatItem.Day("Today"),
                mediaFull("1", false, "IMAGE", "", "9:30 PM", 30f, quote = WaQuote(you, true, "Sud")),
                mediaFull("2", true, "IMAGE", "", "9:31 PM", 30f, status = "DELIVERED", quote = WaQuote(pavan, false, "Sud fir"))
            )
        )
    }
}
