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
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sirrlevi.whatsupp.ContactInfoScreen
import com.sirrlevi.whatsupp.HomeScreen
import kotlinx.coroutines.flow.first
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sirrlevi.whatsupp.ChatScreen
import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Calendar

/**
 * Draws the real ChatScreen of the app (real Room database in memory, without promotional overlays) at the
 * reference phone size, to see the whole screen the way the app composes it. Only runs in the screenshots workflow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w270dp-h602dp-640dpi")
class AppScreenRenderTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var database: WhatsuppDatabase? = null

    @After
    fun tearDown() {
        database?.close()
    }

    private fun enableDrawing(v: View) {
        if (v.javaClass.name.startsWith("androidx.compose.ui.platform.AndroidComposeView")) {
            try {
                v.javaClass.methods.firstOrNull { it.name == "setDrawingEnabled" && it.parameterTypes.size == 1 }?.invoke(v, true)
            } catch (e: Throwable) {
                println("DRAWING failed $e")
            }
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) enableDrawing(v.getChildAt(i))
    }

    private fun today(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun yesterday(hour: Int, minute: Int): Long = today(hour, minute) - 24L * 60 * 60 * 1000

    @Test
    fun realChatScreenDark() {
        val db = newDatabase()
        val contact = ContactEntity(id = "c1", name = "Sam Taylor")
        val longText = "I was thinking we could try the new place near the station. They have a nice rooftop and the food " +
            "is supposed to be really good, but we should book a table first."
        runBlocking {
            db.contactDao().upsert(contact)
            val list = listOf(
                MessageEntity("m1", "c1", "Hey, are you free this evening?", outgoing = false, timestamp = yesterday(21, 5)),
                MessageEntity("m2", "c1", "Yes, after seven works for me", outgoing = true, timestamp = today(18, 42), status = "READ"),
                MessageEntity("m3", "c1", "Where should we meet?", outgoing = true, timestamp = today(18, 42), status = "DELIVERED"),
                MessageEntity("m4", "c1", longText, outgoing = false, timestamp = today(18, 44)),
                MessageEntity("m5", "c1", "Sounds perfect, I will call them now", outgoing = true, timestamp = today(18, 45), replyToId = "m4"),
                MessageEntity("m6", "c1", "Great, see you there", outgoing = false, timestamp = today(18, 46), reactions = "👍"),
                MessageEntity("m7", "c1", "Ok", outgoing = true, timestamp = today(18, 47), status = "SENT"),
                MessageEntity("m8", "c1", "Running ten minutes late, sorry about that. Start without me if you are hungry",
                    outgoing = true, timestamp = today(18, 58), edited = true)
            )
            list.forEach { db.messageDao().insert(it) }
        }

        renderScreen("app_chat_dark") {
            ChatScreen(contact = contact, database = db, onBack = {}, onProfile = {}, onNotify = {})
        }
    }

    /** Shows [content] at the reference phone density under a 87 px status bar, lets it settle and saves a PNG. */
    private fun renderScreen(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            // The reference phone is 2.75 px per dp; the test window is 4.0, so pin the density like the phone.
            CompositionLocalProvider(LocalDensity provides Density(2.75f, 1f)) {
                Box(Modifier.fillMaxSize().background(Color(0xFF0B1014)).padding(top = (87f / 2.75f).dp)) {
                    content()
                }
            }
        }
        repeat(60) {
            rule.mainClock.advanceTimeByFrame()
            Thread.sleep(10)
        }
        rule.mainClock.advanceTimeBy(600)

        val decor = rule.activity.window.decorView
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

    private fun newDatabase(): WhatsuppDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, WhatsuppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build().also { database = it }
    }

    @Test
    fun realContactInfoDark() {
        val db = newDatabase()
        val contact = ContactEntity(id = "p1", name = "Sam Taylor", phone = "+1 555 010 4477")
        runBlocking {
            db.contactDao().upsert(contact)
            db.messageDao().insert(MessageEntity("p-m1", "p1", "Hello", outgoing = false, timestamp = today(10, 0)))
        }
        renderScreen("app_contact_info_dark") {
            ContactInfoScreen(contact = contact, database = db, onBack = {}, onEdit = {}, onNotify = {})
        }
    }

    @Test
    fun realHomeScreenDark() {
        val db = newDatabase()
        runBlocking {
            fun contact(id: String, name: String, pinned: Boolean = false) =
                ContactEntity(id = id, name = name, isPinned = pinned, createdAt = today(9, 0))
            val people = listOf(
                contact("h1", "Alex Morgan"), contact("h2", "Sam Taylor"), contact("h3", "Riverside Bank"),
                contact("h4", "Office Group"), contact("h5", "Study Center"), contact("h6", "Quick Loans")
            )
            people.forEach { db.contactDao().upsert(it) }
            db.messageDao().insert(MessageEntity("n1", "h1", "Hi?", outgoing = true, timestamp = today(22, 49), status = "DELIVERED"))
            db.messageDao().insert(MessageEntity("n2", "h2", "Hi", outgoing = true, timestamp = today(22, 33), status = "READ"))
            db.messageDao().insert(MessageEntity("n3", "h3", "Hi Customer, your loan details are available on the app now", outgoing = false, timestamp = today(17, 45)))
            db.messageDao().insert(MessageEntity("n4", "h4", "Jordan: Everyone please bring your jackets tomorrow morning", outgoing = false, timestamp = today(16, 21)))
            db.messageDao().insert(MessageEntity("n5", "h5", "Session invitation confirmation: Dear Learner, your session starts soon", outgoing = false, timestamp = today(14, 34)))
            db.messageDao().insert(MessageEntity("n6", "h6", "Unlocked - 5 Lakh personal loan eligibility check", outgoing = false, timestamp = yesterday(11, 30)))
        }
        val contacts = runBlocking { db.contactDao().observeAll().first() }
        renderScreen("app_home_dark") {
            HomeScreen(
                contacts = contacts,
                database = db,
                onOpenChat = {}, onNewContact = {}, onManageContacts = {}, onSettings = {}, onNotify = {}
            )
        }
    }

    @Test
    fun realHomeScreenWithSelectedChatsDark() {
        val db = newDatabase()
        runBlocking {
            listOf("Alex Morgan", "Sam Taylor", "Riverside Bank", "Office Group").forEachIndexed { i, name ->
                db.contactDao().upsert(ContactEntity(id = "s$i", name = name, createdAt = today(9, 0)))
                db.messageDao().insert(MessageEntity("sm$i", "s$i", "Message number $i", outgoing = i % 2 == 0, timestamp = today(22, 49 - i), status = "READ"))
            }
        }
        val contacts = runBlocking { db.contactDao().observeAll().first() }
        renderScreen("app_home_selected_dark") {
            HomeScreen(
                contacts = contacts,
                database = db,
                onOpenChat = {}, onNewContact = {}, onManageContacts = {}, onSettings = {}, onNotify = {},
                initialSelection = setOf("s1", "s3")
            )
        }
    }

    private companion object {
        const val WIDTH = 1080
        const val HEIGHT = 2408
    }
}
