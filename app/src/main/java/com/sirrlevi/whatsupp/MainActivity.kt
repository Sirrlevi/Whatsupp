@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.sirrlevi.whatsupp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.content.Intent
import androidx.room.withTransaction
import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sirrlevi.whatsupp.chat.CallInfo
import com.sirrlevi.whatsupp.chat.CallResult
import com.sirrlevi.whatsupp.chat.NoticeInfo
import com.sirrlevi.whatsupp.chat.VoiceInfo
import com.sirrlevi.whatsupp.importer.AudioDuration
import com.sirrlevi.whatsupp.ui.WaSendAsStrip
import androidx.compose.material.icons.automirrored.filled.Reply
import com.sirrlevi.whatsupp.data.ChatCleanup
import com.sirrlevi.whatsupp.data.ContactEntity
import com.sirrlevi.whatsupp.data.MessageEntity
import com.sirrlevi.whatsupp.data.WhatsuppDatabase
import com.sirrlevi.whatsupp.importer.ChatLocalBackupScheduler
import com.sirrlevi.whatsupp.media.GiphyApi
import com.sirrlevi.whatsupp.media.StickerCutoutMaker
import com.sirrlevi.whatsupp.ui.WaMediaPickerSheet
import com.sirrlevi.whatsupp.ui.ChatFormatting
import com.sirrlevi.whatsupp.ui.LocalWaPalette
import com.sirrlevi.whatsupp.ui.WaEmojiText
import com.sirrlevi.whatsupp.ui.WaMediaViewer
import com.sirrlevi.whatsupp.ui.WhatsAppEmojiAssets
import com.sirrlevi.whatsupp.ui.WhatsAppEmojiPickerDialog
import com.sirrlevi.whatsupp.ui.rememberChatTransferHost
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Edit
import com.sirrlevi.whatsupp.ui.HomeBarButton
import com.sirrlevi.whatsupp.ui.TOP_BAR_HEIGHT
import com.sirrlevi.whatsupp.ui.WaInfoRow
import com.sirrlevi.whatsupp.ui.WaStorageIcon
import com.sirrlevi.whatsupp.ui.WaDisappearingIcon
import com.sirrlevi.whatsupp.ui.WaChatLockIcon
import com.sirrlevi.whatsupp.ui.WaSwitch
import com.sirrlevi.whatsupp.ui.WaMediaHeading
import com.sirrlevi.whatsupp.ui.WaMediaStrip
import com.sirrlevi.whatsupp.ui.WaProfileAction
import com.sirrlevi.whatsupp.ui.WaProfileTop
import com.sirrlevi.whatsupp.ui.WaRupeeIcon
import com.sirrlevi.whatsupp.ui.WaArchivedRow
import com.sirrlevi.whatsupp.ui.WaBottomNav
import com.sirrlevi.whatsupp.ui.WaChatRow
import com.sirrlevi.whatsupp.ui.WaChatScaffold
import com.sirrlevi.whatsupp.ui.WaChipRow
import com.sirrlevi.whatsupp.ui.WaChipSpec
import com.sirrlevi.whatsupp.ui.WaDefaultAvatar
import com.sirrlevi.whatsupp.ui.WaHomeHeader
import com.sirrlevi.whatsupp.ui.WaSelectionHeader
import com.sirrlevi.whatsupp.ui.WaNewChatFab
import com.sirrlevi.whatsupp.ui.WaSearchField
import com.sirrlevi.whatsupp.ui.WaDensityRoot
import com.sirrlevi.whatsupp.ui.WaDoodleWallpaper
import com.sirrlevi.whatsupp.ui.rememberWallpaperIsAlreadyDark
import com.sirrlevi.whatsupp.ui.WaInputBar
import com.sirrlevi.whatsupp.ui.WaMessageList
import com.sirrlevi.whatsupp.ui.WaPalettes
import com.sirrlevi.whatsupp.ui.WaQuote
import com.sirrlevi.whatsupp.ui.WaReplyPreview
import com.sirrlevi.whatsupp.ui.WaScrollFab
import com.sirrlevi.whatsupp.ui.nextDayStart
import com.sirrlevi.whatsupp.ui.previousDayStart
import com.sirrlevi.whatsupp.ui.WaTopBar
import com.sirrlevi.whatsupp.ui.buildChatItems
import com.sirrlevi.whatsupp.ui.px
import com.sirrlevi.whatsupp.update.UpdateController
import com.sirrlevi.whatsupp.update.UpdateDialog
import com.sirrlevi.whatsupp.update.UpdateUiState
import com.sirrlevi.whatsupp.update.summary
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.DragInteraction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private object ThemeState {
    var mode by mutableStateOf("system")
    var systemIsDark by mutableStateOf(true)
    val isDark: Boolean get() = when (mode) {
        "dark" -> true
        "light" -> false
        else -> systemIsDark
    }
}

private object WallpaperState {
    var defaultUri by mutableStateOf<String?>(null)
}

private val AppBg: Color get() = if (ThemeState.isDark) Color(0xFF0B141A) else Color(0xFFF7F9FA)
private val AppSurface: Color get() = if (ThemeState.isDark) Color(0xFF202C33) else Color(0xFFFFFFFF)
private val AppSurface2: Color get() = if (ThemeState.isDark) Color(0xFF111B21) else Color(0xFFF0F2F5)
private val AppGreen: Color get() = if (ThemeState.isDark) Color(0xFF075E54) else Color(0xFF008069)
private val AppAccent: Color get() = if (ThemeState.isDark) Color(0xFF00A884) else Color(0xFF008069)
private val AppText: Color get() = if (ThemeState.isDark) Color(0xFFE9EDEF) else Color(0xFF111B21)
private val AppMuted: Color get() = if (ThemeState.isDark) Color(0xFF8696A0) else Color(0xFF667781)
private val IncomingBubble: Color get() = if (ThemeState.isDark) Color(0xFF202C33) else Color(0xFFFFFFFF)
private val OutgoingBubble: Color get() = if (ThemeState.isDark) Color(0xFF005C4B) else Color(0xFFD9FDD3)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = WhatsuppDatabase.get(applicationContext)
        val preferences = getSharedPreferences("whatsupp-preferences", Context.MODE_PRIVATE)
        ThemeState.mode = preferences.getString("theme_mode", "system") ?: "system"
        WallpaperState.defaultUri = preferences.getString("default_chat_wallpaper", null)
        ThemeState.systemIsDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        sharedChat.value = chatUriFrom(intent)
        // Read the emoji catalogue in the background now, so the first chat that opens already draws its emoji
        // with the WhatsApp artwork instead of showing the system emoji for a frame.
        val appContext = applicationContext
        Thread { WhatsAppEmojiAssets.loadCatalog(appContext) }.apply { isDaemon = true }.start()
        setContent {
            val scheme = if (ThemeState.isDark) {
                darkColorScheme(
                    primary = AppAccent,
                    onPrimary = Color.White,
                    secondary = Color(0xFF53BDEB),
                    background = AppBg,
                    onBackground = AppText,
                    surface = AppSurface,
                    onSurface = AppText,
                    surfaceVariant = AppSurface2,
                    onSurfaceVariant = AppMuted
                )
            } else {
                lightColorScheme(
                    primary = AppAccent,
                    onPrimary = Color.White,
                    secondary = Color(0xFF087F72),
                    background = AppBg,
                    onBackground = AppText,
                    surface = AppSurface,
                    onSurface = AppText,
                    surfaceVariant = AppSurface2,
                    onSurfaceVariant = AppMuted
                )
            }
            SideEffect {
                window.statusBarColor = AppBg.toArgb()
                window.navigationBarColor = AppBg.toArgb()
                val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !ThemeState.isDark
                controller.isAppearanceLightNavigationBars = !ThemeState.isDark
            }
            MaterialTheme(colorScheme = scheme) {
                WhatsuppApp(database, sharedChat.value, onSharedChatHandled = { sharedChat.value = null })
            }
        }
    }

    // A chat file shared into the app (an export from the phone's share sheet).
    private val sharedChat = androidx.compose.runtime.mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        chatUriFrom(intent)?.let { sharedChat.value = it }
    }

    @Suppress("DEPRECATION")
    private fun chatUriFrom(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_SEND) return null
        return if (android.os.Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
    }
}

@Composable
private fun WhatsuppApp(database: WhatsuppDatabase, sharedChat: Uri? = null, onSharedChatHandled: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(database) { ChatLocalBackupScheduler.ensure(context, database) }
    val contacts by database.contactDao().observeAll().collectAsState(initial = emptyList())
    var route by remember { mutableStateOf("home") }
    var activeContact by remember { mutableStateOf<ContactEntity?>(null) }
    var editingContact by remember { mutableStateOf<ContactEntity?>(null) }
    var showNewContact by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(ThemeState.mode) }
    var defaultWallpaperUri by remember { mutableStateOf(WallpaperState.defaultUri) }
    var myAvatarUri by remember {
        mutableStateOf(
            context.getSharedPreferences("whatsupp-preferences", Context.MODE_PRIVATE)
                .getString("my_profile_avatar", null)
        )
    }
    var snackbarText by remember { mutableStateOf<String?>(null) }
    val snackbarHost = remember { androidx.compose.material3.SnackbarHostState() }
    val updateController = remember { UpdateController(context.applicationContext, scope) }
    val updateState by updateController.state.collectAsState()
    var showUpdateDialog by remember { mutableStateOf(false) }
    var dismissedUpdateCode by remember { mutableStateOf(0L) }

    // Look for a new build whenever the app opens or comes back to the front.
    LifecycleResumeEffect(Unit) {
        updateController.onAppResumed()
        onPauseOrDispose { }
    }
    // A newer build was found: open the update dialog once per version (until the user dismisses it).
    LaunchedEffect(updateState) {
        val available = updateState as? UpdateUiState.Available
        if (available != null && available.info.versionCode != dismissedUpdateCode) {
            showUpdateDialog = true
        }
    }

    LaunchedEffect(snackbarText) {
        snackbarText?.let {
            snackbarHost.showSnackbar(it)
            snackbarText = null
        }
    }

    fun notify(message: String) { snackbarText = message }
    val transfer = rememberChatTransferHost(
        database = database,
        contacts = contacts,
        notify = ::notify,
        openChat = { contact -> activeContact = contact; route = "chat" }
    )
    // A chat file shared into the app (WhatsApp → Export chat → Whatsupp) opens the import dialog.
    LaunchedEffect(sharedChat) {
        sharedChat?.let { transfer.importFile(it, null); onSharedChatHandled() }
    }
    fun saveContact(contact: ContactEntity) {
        scope.launch {
            database.contactDao().upsert(contact)
            if (activeContact?.id == contact.id) activeContact = contact
            ChatLocalBackupScheduler.schedule(context, database)
            showNewContact = false
            editingContact = null
            notify("Contact saved on this device")
        }
    }

    Scaffold(
        containerColor = if (route == "chat") (if (ThemeState.isDark) WaPalettes.Dark else WaPalettes.Light).topBar else AppBg,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHost) }
    ) { padding ->
        // On Android 15+ the window is edge-to-edge: the Scaffold padding covers the system bars and imePadding
        // lifts the message box above the keyboard (only the part not already covered by the navigation bar).
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            when {
                activeContact != null && route == "chat" -> ChatScreen(
                    contact = activeContact!!,
                    database = database,
                    myAvatarUri = myAvatarUri,
                    onBack = { route = "home"; activeContact = null },
                    onProfile = { route = "profile" },
                    onImportExport = { transfer.openHub(activeContact) },
                    onNotify = ::notify
                )
                activeContact != null && route == "profile" -> ContactInfoScreen(
                    contact = activeContact!!,
                    database = database,
                    onBack = { route = "chat" },
                    onEdit = { editingContact = activeContact; showNewContact = true; route = "home" },
                    onNotify = ::notify
                )
                route == "contacts" -> ContactsScreen(
                    contacts = contacts,
                    onBack = { route = "home" },
                    onAdd = { editingContact = null; showNewContact = true },
                    onOpen = { activeContact = it; route = "chat" },
                    onEdit = { editingContact = it; showNewContact = true },
                    onDelete = { contact ->
                        scope.launch {
                            ChatCleanup.deleteChats(database, listOf(contact.id))
                            withContext(Dispatchers.IO) {
                                ChatCleanup.removeImportedMedia(context, listOf(contact.id))
                                ChatCleanup.removeChatSettings(context, listOf(contact.id))
                            }
                            ChatLocalBackupScheduler.schedule(context, database)
                            notify("Contact deleted")
                        }
                    }
                )
                route == "notifications" -> com.sirrlevi.whatsupp.ui.NotificationSettingsScreen(
                    dark = ThemeState.isDark,
                    onBack = { route = "settings" },
                    onNotify = ::notify
                )
                route == "settings" -> SettingsScreen(
                    updateSummary = updateState.summary(),
                    onOpenNotifications = { route = "notifications" },
                    onOpenUpdates = { showUpdateDialog = true },
                    themeMode = themeMode,
                    defaultWallpaperUri = defaultWallpaperUri,
                    myAvatarUri = myAvatarUri,
                    onMyAvatarChange = { uri ->
                        myAvatarUri = uri
                        val profilePreferences = context.getSharedPreferences("whatsupp-preferences", Context.MODE_PRIVATE)
                        if (uri.isNullOrBlank()) profilePreferences.edit().remove("my_profile_avatar").apply()
                        else profilePreferences.edit().putString("my_profile_avatar", uri).apply()
                    },
                    onThemeModeChange = { selected ->
                        themeMode = selected
                        ThemeState.mode = selected
                        context.getSharedPreferences("whatsupp-preferences", Context.MODE_PRIVATE)
                            .edit().putString("theme_mode", selected).apply()
                    },
                    onDefaultWallpaperChange = { uri ->
                        defaultWallpaperUri = uri
                        WallpaperState.defaultUri = uri
                        context.getSharedPreferences("whatsupp-preferences", Context.MODE_PRIVATE)
                            .edit().putString("default_chat_wallpaper", uri).apply()
                    },
                    onBack = { route = "home" },
                    onManageContacts = { route = "contacts" },
                    onClearData = {
                        scope.launch {
                            database.messageDao().deleteAll()
                            database.contactDao().deleteAll()
                            ChatLocalBackupScheduler.schedule(context, database)
                            route = "home"
                            notify("All local Whatsupp data cleared")
                        }
                    }
                )
                else -> HomeScreen(
                    contacts = contacts,
                    database = database,
                    onOpenChat = { activeContact = it; route = "chat" },
                    onNewContact = { editingContact = null; showNewContact = true },
                    onManageContacts = { route = "contacts" },
                    onSettings = { route = "settings" },
                    onImportExport = { transfer.openHub(null) },
                    onNotify = ::notify
                )
            }
        }
    }

    transfer.Dialogs()

    if (showUpdateDialog) {
        UpdateDialog(
            controller = updateController,
            onDismiss = {
                (updateState as? UpdateUiState.Available)?.let { dismissedUpdateCode = it.info.versionCode }
                showUpdateDialog = false
            }
        )
    }

    if (showNewContact) {
        ContactEditorDialog(
            existing = editingContact,
            onDismiss = { showNewContact = false; editingContact = null },
            onSave = ::saveContact
        )
    }
}

private enum class HomeTab(val label: String) {
    CHATS("Chats"), UPDATES("Updates"), COMMUNITIES("Communities"), CALLS("Calls")
}

@Composable
internal fun HomeScreen(
    contacts: List<ContactEntity>,
    database: WhatsuppDatabase,
    onOpenChat: (ContactEntity) -> Unit,
    onNewContact: () -> Unit,
    onManageContacts: () -> Unit,
    onSettings: () -> Unit,
    onNotify: (String) -> Unit,
    onImportExport: () -> Unit = {},
    /** Chats that start out selected; only the screenshot tests use this. */
    initialSelection: Set<String> = emptySet()
) {
    var tab by remember { mutableStateOf(HomeTab.CHATS) }
    var filter by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    // Chats selected with a long press; while any is selected the app bar offers delete and archive for all of them.
    var selectedChatIds by remember { mutableStateOf(initialSelection) }
    var confirmDeleteChats by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(contacts) {
        val existing = contacts.mapTo(HashSet()) { it.id }
        if (!existing.containsAll(selectedChatIds)) selectedChatIds = selectedChatIds.intersect(existing)
    }
    androidx.activity.compose.BackHandler(enabled = selectedChatIds.isNotEmpty()) { selectedChatIds = emptySet() }
    val latestMessageRows by database.messageDao().observeLatestForAllContacts().collectAsState(initial = emptyList())
    val latestMessages = remember(latestMessageRows) { latestMessageRows.associateBy { it.contactId } }
    val archivedCount = contacts.count { it.isArchived }
    val visibleContacts = contacts
        .filter { it.isArchived == showArchived }
        .filter { search.isBlank() || it.name.contains(search.trim(), true) || it.phone.contains(search.trim()) }
        .filter { contact ->
            when (filter) {
                "Unread" -> latestMessages[contact.id]?.let { !it.outgoing && !it.isDeleted } == true
                "Favorites" -> contact.isPinned
                else -> true
            }
        }
        .sortedWith(
            compareByDescending<ContactEntity> { it.isPinned }
                .thenByDescending { latestMessages[it.id]?.timestamp ?: it.createdAt }
        )

    val waPalette = if (ThemeState.isDark) WaPalettes.Dark else WaPalettes.Light
    val unreadChats = contacts.count { c ->
        !c.isArchived && latestMessages[c.id]?.let { m -> !m.outgoing && !m.isDeleted } == true
    }
    CompositionLocalProvider(LocalWaPalette provides waPalette) {
        WaDensityRoot {
            Column(Modifier.fillMaxSize().background(waPalette.topBar)) {
                if (selectedChatIds.isNotEmpty()) WaSelectionHeader(
                    count = selectedChatIds.size,
                    archiveLabel = if (showArchived) "Unarchive chat" else "Archive chat",
                    unarchive = showArchived,
                    onClose = { selectedChatIds = emptySet() },
                    onDelete = { confirmDeleteChats = true },
                    onArchive = {
                        val targets = contacts.filter { it.id in selectedChatIds }
                        val archive = !showArchived
                        selectedChatIds = emptySet()
                        scope.launch {
                            targets.forEach { database.contactDao().upsert(it.copy(isArchived = archive)) }
                            ChatLocalBackupScheduler.schedule(context, database)
                            onNotify(
                                when {
                                    archive && targets.size == 1 -> "Chat archived"
                                    archive -> "${targets.size} chats archived"
                                    targets.size == 1 -> "Chat unarchived"
                                    else -> "${targets.size} chats unarchived"
                                }
                            )
                        }
                    }
                ) else WaHomeHeader(
                    title = if (showArchived) "Archived" else "Whatsupp",
                    showBack = showArchived,
                    onBack = { showArchived = false; search = ""; filter = "All" },
                    onRupee = { onNotify("Payments are not available in Whatsupp.") },
                    onCamera = { onNotify("Camera preview is not connected; choose an image from a chat attachment instead.") },
                    onMore = { showMenu = true },
                    menu = {
                        androidx.compose.material3.DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Manage contacts") },
                                onClick = { showMenu = false; onManageContacts() },
                                leadingIcon = { Icon(Icons.Default.Contacts, null) }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Import / export chats") },
                                onClick = { showMenu = false; onImportExport() },
                                leadingIcon = { Icon(Icons.Default.SwapVert, null) }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Settings") },
                                onClick = { showMenu = false; onSettings() },
                                leadingIcon = { Icon(Icons.Default.Settings, null) }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("About Whatsupp") },
                                onClick = { showMenu = false; onNotify("Whatsupp stores conversations locally on this device.") },
                                leadingIcon = { Icon(Icons.Default.Info, null) }
                            )
                        }
                    }
                )

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        HomeTab.CHATS -> {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 230.px)) {
                                item(key = "search") {
                                    Column {
                                        Spacer(Modifier.height(12.px))
                                        WaSearchField(value = search, onValueChange = { search = it }, placeholder = "Search")
                                        Spacer(Modifier.height(if (showArchived) 24.px else 67.px))
                                    }
                                }
                                if (!showArchived) {
                                    item(key = "chips") {
                                        Column {
                                            WaChipRow(
                                                chips = listOf(
                                                    WaChipSpec("All", filter == "All", { filter = "All"; tab = HomeTab.CHATS }),
                                                    WaChipSpec(
                                                        "Unread", filter == "Unread", { filter = "Unread"; tab = HomeTab.CHATS },
                                                        count = if (unreadChats > 0) (if (unreadChats > 99) "99+" else unreadChats.toString()) else null
                                                    ),
                                                    WaChipSpec("Favorites", filter == "Favorites", { filter = "Favorites"; tab = HomeTab.CHATS })
                                                ),
                                                onAdd = onNewContact
                                            )
                                            Spacer(Modifier.height(43.5f.px))
                                        }
                                    }
                                    item(key = "archived") {
                                        WaArchivedRow(
                                            count = archivedCount,
                                            onClick = { showArchived = true; search = ""; filter = "All"; selectedChatIds = emptySet() }
                                        )
                                    }
                                }
                                if (visibleContacts.isEmpty()) {
                                    item(key = "empty") {
                                        Box(Modifier.fillParentMaxHeight(0.6f)) {
                                            if (showArchived) {
                                                Column(
                                                    Modifier.fillMaxSize().padding(28.px),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.Archive, null, tint = waPalette.muted, modifier = Modifier.size(120.px))
                                                    Spacer(Modifier.height(12.dp))
                                                    Text("No archived chats", color = waPalette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            } else {
                                                EmptyHome(onAdd = onNewContact, onManage = onManageContacts)
                                            }
                                        }
                                    }
                                } else {
                                    items(visibleContacts, key = { it.id }) { contact ->
                                        val last = latestMessages[contact.id]
                                        WaChatRow(
                                            name = contact.name,
                                            time = ChatFormatting.listTime(last?.timestamp ?: contact.createdAt),
                                            preview = last?.let {
                                                if (it.isDeleted) "This message was deleted" else ChatFormatting.preview(it.body, it.kind, it.extra)
                                            } ?: contact.about,
                                            outgoing = last?.outgoing == true && last.isDeleted.not(),
                                            status = last?.status ?: "SENT",
                                            unread = last?.let { !it.outgoing && !it.isDeleted } == true,
                                            pinned = contact.isPinned,
                                            avatar = { mod -> Box(mod) { ContactAvatar(contact, 132.px) } },
                                            selected = contact.id in selectedChatIds,
                                            onClick = {
                                                if (selectedChatIds.isEmpty()) onOpenChat(contact)
                                                else selectedChatIds = if (contact.id in selectedChatIds) selectedChatIds - contact.id else selectedChatIds + contact.id
                                            },
                                            onLongClick = {
                                                selectedChatIds = if (contact.id in selectedChatIds) selectedChatIds - contact.id else selectedChatIds + contact.id
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        HomeTab.UPDATES -> PlaceholderTab("Updates", "Create and manage local status previews.", Icons.Default.Update, onNotify)
                        HomeTab.COMMUNITIES -> PlaceholderTab("Communities", "Your community spaces will appear here.", Icons.Default.Group, onNotify)
                        HomeTab.CALLS -> PlaceholderTab("Calls", "Call history is a local visual record.", Icons.Default.Call, onNotify)
                    }

                    if (tab == HomeTab.CHATS && !showArchived && selectedChatIds.isEmpty()) {
                        WaNewChatFab(
                            onClick = onNewContact,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 46.px, bottom = 46.px)
                        )
                    }
                }

                WaBottomNav(
                    selectedIndex = if (showArchived) -1 else tab.ordinal,
                    chatsBadge = unreadChats,
                    onSelect = { index -> tab = HomeTab.values()[index]; showArchived = false; selectedChatIds = emptySet() }
                )
            }
        }
    }

    if (confirmDeleteChats) {
        val doomed = contacts.filter { it.id in selectedChatIds }
        if (doomed.isEmpty()) {
            confirmDeleteChats = false
        } else {
            AlertDialog(
                onDismissRequest = { confirmDeleteChats = false },
                title = { Text(if (doomed.size == 1) "Delete this chat?" else "Delete ${doomed.size} chats?") },
                text = {
                    Text(
                        (if (doomed.size == 1) "The whole conversation with ${doomed.single().name}" else "These conversations") +
                            " will be removed from this device, with all messages and imported media. This cannot be undone."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val ids = doomed.map { it.id }
                        confirmDeleteChats = false
                        selectedChatIds = emptySet()
                        scope.launch {
                            ChatCleanup.deleteChats(database, ids)
                            withContext(Dispatchers.IO) {
                                ChatCleanup.removeImportedMedia(context, ids)
                                ChatCleanup.removeChatSettings(context, ids)
                            }
                            ChatLocalBackupScheduler.schedule(context, database)
                            onNotify(if (ids.size == 1) "Chat deleted" else "${ids.size} chats deleted")
                        }
                    }) { Text("Delete", color = Color(0xFFFF7777)) }
                },
                dismissButton = { TextButton(onClick = { confirmDeleteChats = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun EmptyHome(onAdd: () -> Unit, onManage: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Chat, null, tint = AppMuted, modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(14.dp))
        Text("Your chats will appear here", color = AppText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("Save a contact, then build a conversation with messages, replies and reactions.", color = AppMuted, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = AppAccent)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add contact") }
        TextButton(onClick = onManage) { Text("Manage contacts") }
    }
}

@Composable
private fun PlaceholderTab(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onNotify: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = AppMuted, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(description, color = AppMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = { onNotify("This section is reserved for future local views.") }) { Text("Got it") }
    }
}

@Composable
private fun ContactAvatar(contact: ContactEntity, size: androidx.compose.ui.unit.Dp) {
    if (!contact.avatarUri.isNullOrBlank()) {
        AsyncImage(model = contact.avatarUri, contentDescription = "${contact.name} profile photo", modifier = Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        WaDefaultAvatar(Modifier.size(size))
    }
}

@Composable
private fun ContactsScreen(
    contacts: List<ContactEntity>, onBack: () -> Unit, onAdd: () -> Unit,
    onOpen: (ContactEntity) -> Unit, onEdit: (ContactEntity) -> Unit, onDelete: (ContactEntity) -> Unit
) {
    var menuContact by remember { mutableStateOf<ContactEntity?>(null) }
    Column(Modifier.fillMaxSize().background(AppBg)) {
        Row(Modifier.fillMaxWidth().height(58.dp).background(AppSurface2).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
            Text("Contacts", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = onAdd) { Icon(Icons.Default.Add, null) }
        }
        Text("SAVED IN WHATSUPP", color = AppMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 18.dp, top = 18.dp, bottom = 8.dp))
        LazyColumn {
            items(contacts, key = { it.id }) { contact ->
                Row(Modifier.fillMaxWidth().combinedClickable(onClick = { onOpen(contact) }, onLongClick = { menuContact = contact }).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    ContactAvatar(contact, 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        WaEmojiText(contact.name, style = MaterialTheme.typography.bodyLarge.copy(color = AppText, fontWeight = FontWeight.SemiBold))
                        WaEmojiText(contact.phone.ifBlank { contact.about }, style = MaterialTheme.typography.bodySmall.copy(color = AppMuted), emojiScale = 1.0f)
                    }
                    IconButton(onClick = { menuContact = contact }) { Icon(Icons.Default.MoreVert, null, tint = AppMuted) }
                }
            }
        }
    }
    menuContact?.let { contact ->
        AlertDialog(
            onDismissRequest = { menuContact = null },
            title = { WaEmojiText(contact.name, style = MaterialTheme.typography.titleLarge) },
            text = { Text("Edit this local contact or remove it from Whatsupp.") },
            confirmButton = { TextButton(onClick = { menuContact = null; onEdit(contact) }) { Text("Edit") } },
            dismissButton = { Row { TextButton(onClick = { menuContact = null; onDelete(contact) }) { Text("Delete", color = Color(0xFFFF6B6B)) }; TextButton(onClick = { menuContact = null }) { Text("Close") } } }
        )
    }
}

@Composable
internal fun ChatScreen(
    contact: ContactEntity, database: WhatsuppDatabase, onBack: () -> Unit,
    onProfile: () -> Unit, onNotify: (String) -> Unit, onImportExport: () -> Unit = {},
    myAvatarUri: String? = null
) {
    val scope = rememberCoroutineScope()
    val messages by database.messageDao().observeForContact(contact.id).collectAsState(initial = emptyList())
    var composer by remember { mutableStateOf("") }
    var showMessageEditor by remember { mutableStateOf(false) }
    var showBatchEditor by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var editorDefaultOutgoing by remember { mutableStateOf(true) }
    var replyTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var sendAsContact by remember(contact.id) { mutableStateOf(false) }
    var editorKind by remember { mutableStateOf("TEXT") }
    var selectedMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedMessageIds by remember(contact.id) { mutableStateOf<Set<String>>(emptySet()) }
    var viewerMessage by remember(contact.id) { mutableStateOf<MessageEntity?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var confirmClearChat by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showChatMenu by remember { mutableStateOf(false) }
    var showSearchMessages by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var isCreatingSticker by remember { mutableStateOf(false) }
    var showReactionEmojiPicker by remember { mutableStateOf(false) }
    var reactionTarget by remember { mutableStateOf<MessageEntity?>(null) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val stickerPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photoUri ->
        if (photoUri != null) {
            scope.launch {
                isCreatingSticker = true
                try {
                    val file = StickerCutoutMaker.create(context, photoUri)
                    database.messageDao().insert(
                        MessageEntity(
                            id = UUID.randomUUID().toString(),
                            contactId = contact.id,
                            kind = "STICKER",
                            attachmentUri = Uri.fromFile(file).toString(),
                            outgoing = !sendAsContact,
                            timestamp = System.currentTimeMillis(),
                            status = "READ",
                            extra = "1.0"
                        )
                    )
                    ChatLocalBackupScheduler.schedule(context, database)
                    onNotify("Cutout sticker created and added to this chat")
                } catch (failure: Exception) {
                    onNotify("Could not create cutout: ${failure.message ?: "try another photo"}")
                } finally {
                    isCreatingSticker = false
                }
            }
        }
    }
    val wallpaperPreferences = remember(contact.id) {
        context.getSharedPreferences("whatsupp-chat-settings", Context.MODE_PRIVATE)
    }
    var wallpaperUri by remember(contact.id) {
        mutableStateOf(wallpaperPreferences.getString("wallpaper_${contact.id}", null) ?: WallpaperState.defaultUri)
    }
    val localView = LocalView.current
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            wallpaperUri = uri.toString()
            wallpaperPreferences.edit().putString("wallpaper_${contact.id}", uri.toString()).apply()
            onNotify("Chat wallpaper saved for ${contact.name}")
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            try {
                val width = localView.width.coerceAtLeast(1)
                val height = localView.height.coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                localView.draw(Canvas(bitmap))
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                }
                bitmap.recycle()
                onNotify("Visible chat screen exported as PNG")
            } catch (_: Exception) {
                onNotify("Could not export this chat screen")
            }
        }
    }

    val chatItems = remember(messages, contact.name, contact.avatarUri, myAvatarUri) {
        buildChatItems(messages, contact.name, contactAvatarUri = contact.avatarUri, myAvatarUri = myAvatarUri)
    }
    LaunchedEffect(messages) {
        val validIds = messages.asSequence().filterNot { it.isDeleted }.map { it.id }.toSet()
        selectedMessageIds = selectedMessageIds.intersect(validIds)
    }
    // The list jumps to the newest message when the chat opens and when a message is added, never when one is edited
    // or deleted: wherever the person scrolled to stays put.
    var lastItemKey by remember(contact.id) { mutableStateOf<String?>(null) }
    var lastItemCount by remember(contact.id) { mutableStateOf(0) }
    LaunchedEffect(chatItems) {
        val newestKey = chatItems.lastOrNull()?.key
        val opened = lastItemKey == null
        val messageAdded = chatItems.size > lastItemCount && newestKey != lastItemKey
        lastItemKey = newestKey
        lastItemCount = chatItems.size
        if (chatItems.isNotEmpty() && (opened || messageAdded)) listState.animateScrollToItem(chatItems.lastIndex)
    }
    // The up / down arrows show while the person scrolls and fade away a moment after the list stops moving. Tapping one
    // hops to the start (date chip) of the previous / next day; a long press goes to the very first / latest message.
    var scrollArrowsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) scrollArrowsVisible = true
        }
    }
    LaunchedEffect(scrollArrowsVisible, listState.isScrollInProgress) {
        if (scrollArrowsVisible && !listState.isScrollInProgress) {
            delay(1200)
            scrollArrowsVisible = false
        }
    }

    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            val mime = context.contentResolver.getType(uri).orEmpty()
            val mediaKind = if (mime.startsWith("video/")) "VIDEO" else "IMAGE"
            scope.launch {
                database.messageDao().insert(MessageEntity(
                    id = UUID.randomUUID().toString(), contactId = contact.id,
                    body = "", kind = mediaKind, attachmentUri = uri.toString(), outgoing = !sendAsContact,
                    timestamp = System.currentTimeMillis(), status = "READ"
                ))
                ChatLocalBackupScheduler.schedule(context, database)
                onNotify(if (mediaKind == "VIDEO") "Video added to this conversation" else "Photo added to this conversation")
            }
        }
    }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            scope.launch {
                val seconds = withContext(Dispatchers.IO) { AudioDuration.read(context, uri) } ?: 0
                database.messageDao().insert(MessageEntity(
                    id = UUID.randomUUID().toString(), contactId = contact.id,
                    body = "", kind = "AUDIO", attachmentUri = uri.toString(), outgoing = !sendAsContact,
                    timestamp = System.currentTimeMillis(), status = "READ",
                    extra = VoiceInfo(seconds, played = true).encode()
                ))
                ChatLocalBackupScheduler.schedule(context, database)
                onNotify("Voice note added to this conversation")
            }
        }
    }

    val waPalette = if (ThemeState.isDark) WaPalettes.Dark else WaPalettes.Light
    CompositionLocalProvider(LocalWaPalette provides waPalette) {
        WaDensityRoot {
            WaChatScaffold(
                topInset = Modifier,
                bottomInset = Modifier,
                wallpaper = {
                    if (!wallpaperUri.isNullOrBlank()) {
                        // WhatsApp's own dark wallpaper is already nearly black; dimming it again would erase it.
                        val showAsIs = ThemeState.isDark && rememberWallpaperIsAlreadyDark(wallpaperUri)
                        AsyncImage(
                            model = wallpaperUri,
                            contentDescription = "Chat wallpaper",
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                            alpha = if (showAsIs) 1f else if (ThemeState.isDark) 0.42f else 0.56f
                        )
                        if (!showAsIs) {
                            Box(
                                Modifier.matchParentSize().background(
                                    if (ThemeState.isDark) Color.Black.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.24f)
                                )
                            )
                        }
                    } else {
                        WaDoodleWallpaper(Modifier.matchParentSize())
                    }
                },
                topBar = {
                    if (selectedMessageIds.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().height(TOP_BAR_HEIGHT.px).background(waPalette.topBar).padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { selectedMessageIds = emptySet() }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = waPalette.icon)
                            }
                            Text("${selectedMessageIds.size} selected", color = waPalette.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (selectedMessageIds.size == 1) {
                                val single = messages.firstOrNull { it.id == selectedMessageIds.first() }
                                if (single != null && single.kind != "NOTICE") {
                                    IconButton(onClick = { replyTarget = single; selectedMessageIds = emptySet() }) {
                                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "Reply", tint = waPalette.icon)
                                    }
                                }
                            }
                            TextButton(onClick = {
                                selectedMessageIds = messages.filterNot { it.isDeleted }.mapTo(LinkedHashSet()) { it.id }
                            }) { Text("Select all", color = waPalette.text) }
                            TextButton(onClick = {
                                val selected = messages.filter { it.id in selectedMessageIds }
                                if (selected.size == 1) {
                                    selectedMessage = selected.single()
                                    selectedMessageIds = emptySet()
                                } else {
                                    val text = selected.sortedBy { it.timestamp }.joinToString("\n") {
                                        "${if (it.outgoing) "You" else contact.name}: ${it.body}"
                                    }
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Whatsupp messages", text))
                                    onNotify("Copied ${selected.size} messages")
                                }
                            }) { Text(if (selectedMessageIds.size == 1) "More" else "Copy", color = waPalette.text) }
                            IconButton(onClick = { confirmBulkDelete = true }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete selected messages", tint = Color(0xFFFF7777))
                            }
                        }
                    } else {
                        WaTopBar(
                            name = contact.name,
                            subtitle = contact.about.takeIf { it.isNotBlank() && it != "Available" },
                            onBack = onBack,
                            onProfile = onProfile,
                            onVideo = { onNotify("Video calls are not connected in Whatsupp. No call was placed.") },
                            onCall = { onNotify("Calls are local only. No call was placed.") },
                            onMore = { showChatMenu = true },
                            avatar = { mod -> Box(mod) { ContactAvatar(contact, 99.px) } },
                            menu = {
                                androidx.compose.material3.DropdownMenu(expanded = showChatMenu, onDismissRequest = { showChatMenu = false }) {
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Wallpaper") }, leadingIcon = { Icon(Icons.Default.Wallpaper, null) }, onClick = {
                                        showChatMenu = false
                                        wallpaperPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    })
                                    if (!wallpaperUri.isNullOrBlank()) {
                                        androidx.compose.material3.DropdownMenuItem(text = { Text("Remove wallpaper") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = {
                                            showChatMenu = false
                                            wallpaperUri = WallpaperState.defaultUri
                                            wallpaperPreferences.edit().remove("wallpaper_${contact.id}").apply()
                                            onNotify("Default chat wallpaper restored")
                                        })
                                    }
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Search in chat") }, leadingIcon = { Icon(Icons.Default.Search, null) }, onClick = { showChatMenu = false; showSearchMessages = true })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Save chat image") }, leadingIcon = { Icon(Icons.Default.CameraAlt, null) }, onClick = {
                                        showChatMenu = false
                                        exportLauncher.launch("Whatsupp-${contact.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}-chat.png")
                                    })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Import / export chat") }, leadingIcon = { Icon(Icons.Default.SwapVert, null) }, onClick = { showChatMenu = false; onImportExport() })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Contact info") }, leadingIcon = { Icon(Icons.Default.Info, null) }, onClick = { showChatMenu = false; onProfile() })
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("Clear this chat", color = Color(0xFFFF7777)) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF7777)) },
                                        onClick = { showChatMenu = false; confirmClearChat = true }
                                    )
                                }
                            }
                        )
                    }
                },
                list = { listModifier ->
                    if (chatItems.isEmpty()) {
                        Column(
                            listModifier.padding(24.px),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("No messages yet", color = waPalette.text)
                            Text("Add messages to build this conversation.", color = waPalette.secondary, fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { editingMessage = null; editorKind = "TEXT"; editorDefaultOutgoing = true; showMessageEditor = true },
                                colors = ButtonDefaults.buttonColors(containerColor = waPalette.green, contentColor = waPalette.onGreen)
                            ) { Text("Create first message") }
                        }
                    } else {
                        viewerMessage?.let { vm ->
                            WaMediaViewer(
                                kind = vm.kind,
                                uri = vm.attachmentUri.orEmpty(),
                                title = if (vm.outgoing) "You" else contact.name,
                                subtitle = java.text.SimpleDateFormat("d MMMM, h:mm a", java.util.Locale.ENGLISH).format(java.util.Date(vm.timestamp)),
                                caption = vm.body,
                                onDismiss = { viewerMessage = null }
                            )
                        }
                        WaMessageList(
                            items = chatItems,
                            state = listState,
                            selectedIds = selectedMessageIds,
                            onLongClick = { id ->
                                if (selectedMessageIds.isEmpty()) selectedMessageIds = setOf(id)
                                else selectedMessageIds = if (id in selectedMessageIds) selectedMessageIds - id else selectedMessageIds + id
                            },
                            onClick = { id ->
                                if (selectedMessageIds.isNotEmpty()) {
                                    selectedMessageIds = if (id in selectedMessageIds) selectedMessageIds - id else selectedMessageIds + id
                                } else {
                                    messages.firstOrNull { it.id == id }
                                        ?.takeIf { it.kind in setOf("IMAGE", "VIDEO", "GIF", "STICKER") && !it.attachmentUri.isNullOrBlank() }
                                        ?.let { viewerMessage = it }
                                }
                            },
                            onSwipeReply = { id ->
                                messages.firstOrNull { it.id == id && !it.isDeleted && it.kind != "NOTICE" }?.let { replyTarget = it }
                            },
                            modifier = listModifier
                        )
                    }
                },
                inputBar = {
                    Column {
                        if (replyTarget != null || sendAsContact) {
                            WaSendAsStrip(
                                contactName = contact.name,
                                asContact = sendAsContact,
                                onChange = { sendAsContact = it }
                            )
                        }
                        replyTarget?.let { target ->
                            WaReplyPreview(
                                quote = WaQuote(
                                    title = if (target.outgoing) "You" else contact.name,
                                    fromMe = target.outgoing,
                                    text = ChatFormatting.quotePreview(target.body, target.kind, target.extra),
                                    kind = target.kind,
                                    thumbnailUri = if (target.kind == "IMAGE") target.attachmentUri else null
                                ),
                                onClose = { replyTarget = null }
                            )
                        }
                        WaInputBar(
                            value = composer,
                            onValueChange = { composer = it },
                            onEmoji = { showEmojiPicker = true },
                            onAttach = { showAttachMenu = true },
                            onCamera = {
                                attachLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            },
                            onAction = {
                                if (composer.isNotBlank()) {
                                    scope.launch {
                                        database.messageDao().insert(MessageEntity(
                                            id = UUID.randomUUID().toString(), contactId = contact.id,
                                            body = composer.trim(), outgoing = !sendAsContact,
                                            timestamp = System.currentTimeMillis(), status = "READ",
                                            replyToId = replyTarget?.id
                                        ))
                                        ChatLocalBackupScheduler.schedule(context, database)
                                        composer = ""
                                        replyTarget = null
                                    }
                                } else {
                                    audioLauncher.launch(arrayOf("audio/*"))
                                }
                            },
                            attachMenu = {
                                androidx.compose.material3.DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Photo or video") }, onClick = { showAttachMenu = false; attachLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, leadingIcon = { Icon(Icons.Default.Image, null) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Create message with details") }, onClick = { showAttachMenu = false; editingMessage = null; editorKind = "TEXT"; editorDefaultOutgoing = !sendAsContact; showMessageEditor = true }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text(if (sendAsContact) "Stop sending as ${contact.name}" else "Send as ${contact.name}") }, onClick = { showAttachMenu = false; sendAsContact = !sendAsContact }, leadingIcon = { Icon(Icons.Default.Contacts, null) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Add call or missed call") }, onClick = { showAttachMenu = false; editingMessage = null; editorKind = "CALL"; editorDefaultOutgoing = !sendAsContact; showMessageEditor = true }, leadingIcon = { Icon(Icons.Default.Call, null) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Add voice note") }, onClick = { showAttachMenu = false; editingMessage = null; editorKind = "AUDIO"; editorDefaultOutgoing = !sendAsContact; showMessageEditor = true }, leadingIcon = { Icon(Icons.Default.Mic, null) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Add notice (encryption etc.)") }, onClick = { showAttachMenu = false; editingMessage = null; editorKind = "NOTICE"; editorDefaultOutgoing = false; showMessageEditor = true }, leadingIcon = { Icon(Icons.Default.Info, null) })
                                    androidx.compose.material3.DropdownMenuItem(text = { Text("Add multiple messages") }, onClick = { showAttachMenu = false; showBatchEditor = true }, leadingIcon = { Icon(Icons.Default.Chat, null) })
                                }
                            }
                        )
                    }
                },
                overlay = {
                    Column(
                        Modifier.align(Alignment.BottomEnd).padding(end = 33.25f.px, bottom = 51.75f.px),
                        horizontalAlignment = Alignment.End
                    ) {
                        AnimatedVisibility(
                            visible = scrollArrowsVisible && chatItems.isNotEmpty() && listState.canScrollBackward,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            WaScrollFab(
                                unread = 0,
                                up = true,
                                contentDescription = "Previous day",
                                onClick = {
                                    scrollArrowsVisible = true
                                    scope.launch { listState.animateScrollToItem(previousDayStart(chatItems, listState.firstVisibleItemIndex)) }
                                },
                                onLongClick = {
                                    scrollArrowsVisible = true
                                    scope.launch { listState.animateScrollToItem(0) }
                                }
                            )
                        }
                        AnimatedVisibility(
                            visible = scrollArrowsVisible && chatItems.isNotEmpty() && listState.canScrollForward,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            WaScrollFab(
                                unread = 0,
                                contentDescription = "Next day",
                                onClick = {
                                    scrollArrowsVisible = true
                                    scope.launch { listState.animateScrollToItem(nextDayStart(chatItems, listState.firstVisibleItemIndex)) }
                                },
                                onLongClick = {
                                    scrollArrowsVisible = true
                                    scope.launch { listState.animateScrollToItem(chatItems.lastIndex) }
                                }
                            )
                        }
                    }
                }
            )
        }
    }

    if (showMessageEditor) {
        MessageEditorDialog(
            contact = contact,
            existing = editingMessage,
            initialReplyTo = replyTarget?.id,
            initialOutgoing = editorDefaultOutgoing,
            initialKind = editorKind,
            allMessages = messages,
            suggestedNoticeTime = messages.minOfOrNull { it.timestamp }?.minus(1000L),
            onDismiss = { showMessageEditor = false; editingMessage = null },
            onSave = { edited ->
                scope.launch { database.messageDao().insert(edited); ChatLocalBackupScheduler.schedule(context, database) }
                showMessageEditor = false
                editingMessage = null
                replyTarget = null
            }
        )
    }
    if (showBatchEditor) {
        BatchMessageEditorDialog(
            contact = contact,
            onDismiss = { showBatchEditor = false },
            onSave = { batch ->
                scope.launch {
                    batch.forEach { database.messageDao().insert(it) }
                    ChatLocalBackupScheduler.schedule(context, database)
                    onNotify("${batch.size} messages added")
                }
                showBatchEditor = false
            }
        )
    }
    selectedMessage?.let { message ->
        MessageActionsDialog(
            message = message,
            onDismiss = { selectedMessage = null },
            onEdit = { selectedMessage = null; editingMessage = message; showMessageEditor = true },
            onReply = { selectedMessage = null; replyTarget = message },
            onReaction = { emoji ->
                scope.launch { database.messageDao().update(message.copy(reactions = ChatFormatting.toggleReaction(message.reactions, emoji))); ChatLocalBackupScheduler.schedule(context, database) }
                selectedMessage = null
            },
            onPickEmoji = {
                reactionTarget = message
                showReactionEmojiPicker = true
                selectedMessage = null
            },
            onDelete = {
                scope.launch { database.messageDao().delete(message.id); ChatLocalBackupScheduler.schedule(context, database) }
                selectedMessage = null
            },
            onChangeDetails = {
                selectedMessage = null
                editingMessage = message
                showMessageEditor = true
            },
            onStatusChange = { status ->
                scope.launch { database.messageDao().update(message.copy(status = status)); ChatLocalBackupScheduler.schedule(context, database) }
                selectedMessage = null
            }
        )
    }
    if (confirmClearChat) {
        AlertDialog(
            onDismissRequest = { confirmClearChat = false },
            title = { Text("Clear this chat?") },
            text = { Text("Every message with ${contact.name} will be removed and the conversation will be empty. The contact stays. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearChat = false
                    selectedMessageIds = emptySet()
                    replyTarget = null
                    scope.launch {
                        val removed = ChatCleanup.clearChat(database, contact.id)
                        withContext(Dispatchers.IO) { ChatCleanup.removeImportedMedia(context, listOf(contact.id)) }
                        ChatLocalBackupScheduler.schedule(context, database)
                        onNotify(if (removed == 0) "This chat was already empty" else "Chat cleared")
                    }
                }) { Text("Clear chat", color = Color(0xFFFF7777)) }
            },
            dismissButton = { TextButton(onClick = { confirmClearChat = false }) { Text("Cancel") } }
        )
    }
    if (confirmBulkDelete) {
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete selected messages?") },
            text = { Text("Delete ${selectedMessageIds.size} selected messages from this conversation? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selectedMessageIds.toList()
                    confirmBulkDelete = false
                    selectedMessageIds = emptySet()
                    scope.launch {
                        try {
                            database.withTransaction {
                                ids.chunked(500).forEach { chunk -> database.messageDao().deleteByIds(chunk) }
                            }
                            ChatLocalBackupScheduler.schedule(context, database)
                            onNotify("Deleted ${ids.size} messages")
                        } catch (e: Exception) {
                            onNotify("Could not delete selected messages: ${e.message ?: "unknown error"}")
                        }
                    }
                }) { Text("Delete", color = Color(0xFFFF7777)) }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") } }
        )
    }
    if (showEmojiPicker) {
        WaMediaPickerSheet(
            onDismiss = { showEmojiPicker = false },
            onEmoji = { emoji -> composer += emoji },
            onSelectGiphy = { item, isSticker ->
                showEmojiPicker = false
                scope.launch {
                    try {
                        GiphyApi.track(context, item.analyticsOnClick)
                        val file = GiphyApi.download(context, item)
                        database.messageDao().insert(
                            MessageEntity(
                                id = UUID.randomUUID().toString(),
                                contactId = contact.id,
                                kind = if (isSticker) "STICKER" else "GIF",
                                attachmentUri = Uri.fromFile(file).toString(),
                                outgoing = !sendAsContact,
                                timestamp = System.currentTimeMillis(),
                                status = "READ",
                                extra = "${item.aspectRatio}|${item.id}"
                            )
                        )
                        ChatLocalBackupScheduler.schedule(context, database)
                        GiphyApi.track(context, item.analyticsOnSend)
                    } catch (failure: Exception) {
                        onNotify("Could not add this media: ${failure.message ?: "download failed"}")
                    }
                }
            },
            onUseLocalSticker = { uri ->
                showEmojiPicker = false
                scope.launch {
                    database.messageDao().insert(
                        MessageEntity(
                            id = UUID.randomUUID().toString(),
                            contactId = contact.id,
                            kind = "STICKER",
                            attachmentUri = uri,
                            outgoing = !sendAsContact,
                            timestamp = System.currentTimeMillis(),
                            status = "READ",
                            extra = "1.0"
                        )
                    )
                    ChatLocalBackupScheduler.schedule(context, database)
                }
            },
            onCreateSticker = {
                showEmojiPicker = false
                stickerPhotoPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }
    if (isCreatingSticker) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Creating sticker cutout") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Removing the background on this device…")
                }
            },
            confirmButton = {}
        )
    }
    if (showReactionEmojiPicker) {
        WhatsAppEmojiPickerDialog(
            onDismiss = { showReactionEmojiPicker = false; reactionTarget = null },
            onSelect = { emoji ->
                reactionTarget?.let { target ->
                    scope.launch {
                        database.messageDao().update(target.copy(reactions = ChatFormatting.toggleReaction(target.reactions, emoji)))
                        ChatLocalBackupScheduler.schedule(context, database)
                    }
                }
                showReactionEmojiPicker = false
                reactionTarget = null
            }
        )
    }
    if (showSearchMessages) {
        SearchMessagesDialog(messages = messages, contactName = contact.name, onDismiss = { showSearchMessages = false })
    }
}

@Composable
private fun MessageActionsDialog(
    message: MessageEntity, onDismiss: () -> Unit, onEdit: () -> Unit,
    onReply: () -> Unit, onReaction: (String) -> Unit, onPickEmoji: () -> Unit, onDelete: () -> Unit,
    onChangeDetails: () -> Unit, onStatusChange: (String) -> Unit
) {
    val emojis = listOf("❤️", "😂", "👍", "😮", "😢", "🙏", "🔥", "🥹", "💀", "👏", "🤝", "✨")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Message options") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("React", color = AppMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                emojis.chunked(6).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        line.forEach { emoji -> TextButton(onClick = { onReaction(emoji) }, contentPadding = PaddingValues(horizontal = 4.dp)) { WaEmojiText(emoji, style = MaterialTheme.typography.titleLarge, emojiScale = 1.0f) } }
                    }
                }
                TextButton(onClick = onPickEmoji) { Text("More emojis") }
                TextButton(onClick = onReply) { Text("Reply") }
                TextButton(onClick = onEdit) { Text("Edit message") }
                TextButton(onClick = onChangeDetails) { Text("Edit sender, time, type and attachment") }
                if (message.outgoing) {
                    Text("Delivery status", color = AppMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = message.status == "SENT", onClick = { onStatusChange("SENT") }, label = { Text("Sent ✓", fontSize = 10.sp) })
                        FilterChip(selected = message.status == "DELIVERED", onClick = { onStatusChange("DELIVERED") }, label = { Text("Delivered ✓✓", fontSize = 10.sp) })
                    }
                    FilterChip(selected = message.status == "READ", onClick = { onStatusChange("READ") }, label = { Text("Seen · blue ✓✓", fontSize = 10.sp) })
                }
                TextButton(onClick = onDelete) { Text("Delete message", color = Color(0xFFFF7777)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}


private data class BatchMessageDraft(
    val id: String = UUID.randomUUID().toString(),
    val body: String = "",
    val outgoing: Boolean = true,
    val dateTime: String = ChatFormatting.dateTimeForEditor(System.currentTimeMillis()),
    val status: String = "READ"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchMessageEditorDialog(
    contact: ContactEntity,
    onDismiss: () -> Unit,
    onSave: (List<MessageEntity>) -> Unit
) {
    var drafts by remember { mutableStateOf(listOf(BatchMessageDraft(), BatchMessageDraft(outgoing = false))) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add messages") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Build a sequence. Each row becomes a separate message in this chat.", color = AppMuted, fontSize = 12.sp)
                drafts.forEachIndexed { index, draft ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppSurface2).padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Message ${index + 1}", color = AppAccent, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (drafts.size > 1) {
                                IconButton(onClick = { drafts = drafts.filterIndexed { i, _ -> i != index } }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Delete, null, tint = AppMuted)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            FilterChip(selected = draft.outgoing, onClick = { drafts = drafts.toMutableList().also { it[index] = draft.copy(outgoing = true) } }, label = { Text("You") })
                            FilterChip(selected = !draft.outgoing, onClick = { drafts = drafts.toMutableList().also { it[index] = draft.copy(outgoing = false) } }, label = { Text(contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                        }
                        OutlinedTextField(
                            value = draft.body,
                            onValueChange = { value -> drafts = drafts.toMutableList().also { it[index] = draft.copy(body = value) } },
                            label = { Text("Message text") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4
                        )
                        OutlinedTextField(
                            value = draft.dateTime,
                            onValueChange = { value -> drafts = drafts.toMutableList().also { it[index] = draft.copy(dateTime = value) } },
                            label = { Text("Date and time") },
                            supportingText = { Text("yyyy-MM-dd HH:mm") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (draft.outgoing) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("SENT", "DELIVERED", "READ").forEach { status ->
                                    FilterChip(
                                        selected = draft.status == status,
                                        onClick = { drafts = drafts.toMutableList().also { it[index] = draft.copy(status = status) } },
                                        label = { Text(when (status) { "READ" -> "Seen"; "DELIVERED" -> "Delivered"; else -> "Sent" }, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { drafts = drafts + BatchMessageDraft(outgoing = drafts.lastOrNull()?.outgoing?.not() ?: false) },
                    modifier = Modifier.fillMaxWidth()
                ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Add another message") }
                error?.let { Text(it, color = Color(0xFFFF7777), fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (drafts.any { it.body.isBlank() }) {
                    error = "Fill in every message or remove the empty row."
                } else {
                    val batch = drafts.map { draft ->
                        MessageEntity(
                            id = UUID.randomUUID().toString(),
                            contactId = contact.id,
                            body = draft.body.trim(),
                            outgoing = draft.outgoing,
                            timestamp = ChatFormatting.parseDateTime(draft.dateTime),
                            status = if (draft.outgoing) draft.status else "READ"
                        )
                    }
                    onSave(batch)
                }
            }) { Text("Add all ${drafts.size}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private val EditorKinds = listOf(
    "TEXT" to "Text", "IMAGE" to "Photo", "VIDEO" to "Video", "AUDIO" to "Voice note",
    "FILE" to "File", "CALL" to "Call", "NOTICE" to "Notice"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageEditorDialog(
    contact: ContactEntity,
    existing: MessageEntity?,
    initialReplyTo: String?,
    initialOutgoing: Boolean,
    onDismiss: () -> Unit,
    onSave: (MessageEntity) -> Unit,
    initialKind: String = "TEXT",
    allMessages: List<MessageEntity> = emptyList(),
    suggestedNoticeTime: Long? = null
) {
    val context = LocalContext.current
    val startKind = existing?.kind ?: initialKind
    val startCall = remember { if (existing?.kind == "CALL") CallInfo.decode(existing.extra) else CallInfo() }
    val startVoice = remember { if (existing?.kind == "AUDIO") VoiceInfo.decode(existing.extra) else VoiceInfo(played = true) }
    var body by remember { mutableStateOf(if (existing?.kind == "CALL") "" else existing?.body.orEmpty()) }
    var dateTime by remember {
        mutableStateOf(
            ChatFormatting.dateTimeForEditor(
                existing?.timestamp ?: (if (startKind == "NOTICE") suggestedNoticeTime else null) ?: System.currentTimeMillis()
            )
        )
    }
    var outgoing by remember { mutableStateOf(existing?.outgoing ?: initialOutgoing) }
    var kind by remember { mutableStateOf(startKind) }
    var attachmentUri by remember { mutableStateOf(existing?.attachmentUri) }
    var status by remember { mutableStateOf(existing?.status ?: "READ") }
    var replyToId by remember { mutableStateOf(initialReplyTo ?: existing?.replyToId) }
    var callVideo by remember { mutableStateOf(startCall.video) }
    var callResult by remember { mutableStateOf(startCall.result) }
    var callLength by remember { mutableStateOf(if (startCall.seconds > 0) VoiceInfo.clock(startCall.seconds) else "1:00") }
    var voiceLength by remember { mutableStateOf(if (startVoice.seconds > 0) VoiceInfo.clock(startVoice.seconds) else "") }
    var voicePlayed by remember { mutableStateOf(startVoice.played) }
    var noticeStyle by remember {
        mutableStateOf(if (existing?.kind == "NOTICE") NoticeInfo.styleOf(existing.extra) else NoticeInfo.ENCRYPTION)
    }
    var error by remember { mutableStateOf<String?>(null) }
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            attachmentUri = uri.toString()
            val mime = context.contentResolver.getType(uri)
            kind = if (mime?.startsWith("video/") == true) "VIDEO" else "IMAGE"
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            attachmentUri = uri.toString()
            val mime = context.contentResolver.getType(uri).orEmpty()
            kind = when {
                mime.startsWith("audio/") -> "AUDIO"
                mime.startsWith("video/") -> "VIDEO"
                mime.startsWith("image/") -> "IMAGE"
                else -> "FILE"
            }
            if (kind == "AUDIO" && voiceLength.isBlank()) {
                AudioDuration.read(context, uri)?.let { voiceLength = VoiceInfo.clock(it) }
            }
        }
    }
    val replyTo = replyToId?.let { id -> allMessages.firstOrNull { it.id == id } }
    val isMedia = kind == "IMAGE" || kind == "VIDEO" || kind == "FILE" || kind == "AUDIO"
    val showStatus = outgoing && kind != "CALL" && kind != "NOTICE"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create message" else "Edit message") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("What do you want to add?", color = AppMuted, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditorKinds.forEach { (key, label) ->
                        FilterChip(
                            selected = kind == key,
                            onClick = {
                                kind = key
                                if (key == "CALL") callResult = CallInfo(result = callResult).forDirection(outgoing).result
                            },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
                if (kind != "NOTICE") {
                    Text(if (kind == "CALL") "Who called?" else "Who is speaking?", color = AppMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = outgoing, onClick = {
                            outgoing = true
                            callResult = CallInfo(result = callResult).forDirection(true).result
                        }, label = { Text("You") })
                        FilterChip(selected = !outgoing, onClick = {
                            outgoing = false
                            callResult = CallInfo(result = callResult).forDirection(false).result
                        }, label = { Text(contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                    }
                }
                if (replyTo != null && kind != "CALL" && kind != "NOTICE") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppSurface2).padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(
                                "Replying to ${if (replyTo.outgoing) "You" else contact.name}",
                                color = if (replyTo.outgoing) AppAccent else Color(0xFFA791FE),
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                ChatFormatting.quotePreview(replyTo.body, replyTo.kind, replyTo.extra),
                                color = AppMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { replyToId = null }) { Text("Remove") }
                    }
                }
                when (kind) {
                    "CALL" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !callVideo, onClick = { callVideo = false }, label = { Text("Voice call") })
                            FilterChip(selected = callVideo, onClick = { callVideo = true }, label = { Text("Video call") })
                        }
                        Text("What happened?", color = AppMuted, fontSize = 12.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CallResult.allowed(outgoing).forEach { result ->
                                FilterChip(
                                    selected = callResult == result,
                                    onClick = { callResult = result },
                                    label = {
                                        Text(
                                            when (result) {
                                                CallResult.ANSWERED -> "Answered"
                                                CallResult.MISSED -> "Missed"
                                                CallResult.SILENCED -> "Silenced (DND)"
                                                CallResult.NO_ANSWER -> "No answer"
                                                CallResult.DECLINED -> "Declined"
                                                CallResult.CANCELLED -> "Cancelled"
                                            },
                                            fontSize = 12.sp
                                        )
                                    }
                                )
                            }
                        }
                        if (callResult == CallResult.ANSWERED) {
                            OutlinedTextField(
                                value = callLength,
                                onValueChange = { callLength = it },
                                label = { Text("How long did the call last?") },
                                supportingText = { Text("Minutes:seconds, e.g. 3:00 shows \"3 mins\"; 1:05:00 shows \"1 hr 5 mins\"") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    "NOTICE" -> {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = noticeStyle == NoticeInfo.ENCRYPTION, onClick = { noticeStyle = NoticeInfo.ENCRYPTION }, label = { Text("Encryption (yellow)", fontSize = 12.sp) })
                            FilterChip(selected = noticeStyle == NoticeInfo.INFO, onClick = { noticeStyle = NoticeInfo.INFO }, label = { Text("Custom notice", fontSize = 12.sp) })
                        }
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text(if (noticeStyle == NoticeInfo.ENCRYPTION) "Text (leave empty for the usual sentence)" else "Notice text") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 5
                        )
                    }
                    "AUDIO" -> {
                        OutlinedTextField(
                            value = voiceLength,
                            onValueChange = { voiceLength = it },
                            label = { Text("Voice note length") },
                            supportingText = { Text("Minutes:seconds, e.g. 0:42") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Already played (blue mic)", modifier = Modifier.weight(1f))
                            Switch(checked = voicePlayed, onCheckedChange = { voicePlayed = it })
                        }
                    }
                    else -> OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(if (kind == "TEXT") "Message text" else "Caption (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 5
                    )
                }
                OutlinedTextField(value = dateTime, onValueChange = { dateTime = it }, label = { Text("Date and time") }, supportingText = { Text("Format: yyyy-MM-dd HH:mm") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (isMedia) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (kind != "AUDIO") {
                            OutlinedButton(onClick = { mediaPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }) {
                                Icon(Icons.Default.Image, null); Spacer(Modifier.width(5.dp)); Text("Media")
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        OutlinedButton(onClick = { filePicker.launch(arrayOf(if (kind == "AUDIO") "audio/*" else "*/*")) }) {
                            Icon(Icons.Default.AttachFile, null); Spacer(Modifier.width(5.dp)); Text(if (kind == "AUDIO") "Audio file (optional)" else "File")
                        }
                    }
                    if (!attachmentUri.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Attachment selected", color = AppAccent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { attachmentUri = null }) { Text("Remove") }
                        }
                    }
                }
                if (showStatus) {
                    Text("Message status", color = AppMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("SENT", "DELIVERED", "READ").forEach { item ->
                            FilterChip(selected = status == item, onClick = { status = item }, label = { Text(item.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) })
                        }
                    }
                }
                error?.let { Text(it, color = Color(0xFFFF7777), fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                var extra = ""
                var storedBody = body.trim()
                var storedAttachment = attachmentUri
                var side = outgoing
                var storedStatus = if (outgoing) status else "READ"
                var problem: String? = null
                when (kind) {
                    "CALL" -> {
                        val seconds = if (callResult == CallResult.ANSWERED) VoiceInfo.parseClock(callLength) else 0
                        if (seconds == null || (callResult == CallResult.ANSWERED && seconds <= 0)) {
                            problem = "Enter the call length as minutes:seconds, for example 3:00."
                        } else {
                            extra = CallInfo(callVideo, callResult, seconds).forDirection(outgoing).encode()
                            storedBody = ""
                            storedAttachment = null
                            storedStatus = "READ"
                        }
                    }
                    "AUDIO" -> {
                        val seconds = VoiceInfo.parseClock(voiceLength)
                            ?: storedAttachment?.let { AudioDuration.read(context, Uri.parse(it)) }
                        if (seconds == null || seconds <= 0) {
                            problem = "Enter how long the voice note is, for example 0:42."
                        } else {
                            extra = VoiceInfo(seconds, voicePlayed).encode()
                            storedBody = ""
                        }
                    }
                    "NOTICE" -> {
                        if (noticeStyle == NoticeInfo.INFO && storedBody.isBlank()) {
                            problem = "Type the notice text."
                        } else {
                            extra = noticeStyle
                            storedAttachment = null
                            side = false
                            storedStatus = "READ"
                        }
                    }
                    else -> if (storedBody.isBlank() && storedAttachment.isNullOrBlank()) {
                        problem = "Add message text or choose an attachment."
                    }
                }
                if (problem != null) {
                    error = problem
                } else {
                    onSave(MessageEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        contactId = contact.id,
                        body = storedBody,
                        kind = kind,
                        attachmentUri = storedAttachment,
                        outgoing = side,
                        timestamp = ChatFormatting.parseDateTime(dateTime),
                        status = storedStatus,
                        replyToId = if (kind == "NOTICE") null else replyToId,
                        edited = existing != null && kind == "TEXT",
                        reactions = existing?.reactions.orEmpty(),
                        extra = extra
                    ))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ContactEditorDialog(existing: ContactEntity?, onDismiss: () -> Unit, onSave: (ContactEntity) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var about by remember { mutableStateOf(existing?.about ?: "Available") }
    var avatarUri by remember { mutableStateOf(existing?.avatarUri) }
    var isPinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            avatarUri = uri.toString()
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
        }
    }
    val phonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            try {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.Contacts.PHOTO_THUMBNAIL_URI
                )
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val photoIndex = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                        if (nameIndex >= 0) name = cursor.getString(nameIndex).orEmpty()
                        if (numberIndex >= 0) phone = cursor.getString(numberIndex).orEmpty()
                        if (photoIndex >= 0) avatarUri = cursor.getString(photoIndex)
                    }
                }
                try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            } catch (_: Exception) {
                error = "Could not import that contact. Enter the details manually."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Save a contact" else "Edit contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!avatarUri.isNullOrBlank()) AsyncImage(model = avatarUri, contentDescription = "Profile photo", modifier = Modifier.size(76.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                else Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFF3B2920)), contentAlignment = Alignment.Center) { Icon(Icons.Default.AccountCircle, null, tint = Color(0xFFE7B18F), modifier = Modifier.size(48.dp)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { imagePicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Icon(Icons.Default.Image, null); Spacer(Modifier.width(5.dp)); Text("Choose photo") }
                    OutlinedButton(onClick = { phonePicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }) { Icon(Icons.Default.Contacts, null); Spacer(Modifier.width(5.dp)); Text("Phone contacts") }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone number (optional)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = about, onValueChange = { about = it }, label = { Text("About / status") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FilterChip(selected = isPinned, onClick = { isPinned = !isPinned }, label = { Text(if (isPinned) "★ Favorite contact" else "☆ Add to favorites") })
                error?.let { Text(it, color = Color(0xFFFF7777), fontSize = 12.sp) }
                Text("Only a local Whatsupp contact is created. No message or call can be made.", color = AppMuted, fontSize = 10.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) error = "Enter a display name."
                else onSave(ContactEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    name = name.trim(), phone = phone.trim(), avatarUri = avatarUri,
                    about = about.trim().ifBlank { "Available" },
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    isPinned = isPinned,
                    notificationsEnabled = existing?.notificationsEnabled ?: true,
                    mediaVisibility = existing?.mediaVisibility ?: true,
                    disappearingMessages = existing?.disappearingMessages ?: false,
                    chatLocked = existing?.chatLocked ?: false,
                    isArchived = existing?.isArchived ?: false
                ))
            }) { Text("Save contact") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun ContactInfoScreen(
    contact: ContactEntity, database: WhatsuppDatabase, onBack: () -> Unit,
    onEdit: () -> Unit, onNotify: (String) -> Unit
) {
    val messages by database.messageDao().observeForContact(contact.id).collectAsState(initial = emptyList())
    val attachments = messages.filter { !it.attachmentUri.isNullOrBlank() }
    val media = attachments.filter { it.kind == "IMAGE" }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var notifications by remember(contact.id) { mutableStateOf(contact.notificationsEnabled) }
    var mediaVisible by remember(contact.id) { mutableStateOf(contact.mediaVisibility) }
    var chatLock by remember(contact.id) { mutableStateOf(contact.chatLocked) }
    var disappearing by remember(contact.id) { mutableStateOf(contact.disappearingMessages) }
    var pinned by remember(contact.id) { mutableStateOf(contact.isPinned) }
    var showSearch by remember { mutableStateOf(false) }
    val waPalette = if (ThemeState.isDark) WaPalettes.Dark else WaPalettes.Light
    var showInfoMenu by remember { mutableStateOf(false) }
    fun saveContact(change: (ContactEntity) -> ContactEntity) {
        scope.launch { database.contactDao().getById(contact.id)?.let { database.contactDao().upsert(change(it)); ChatLocalBackupScheduler.schedule(context, database) } }
    }
    CompositionLocalProvider(LocalWaPalette provides waPalette) {
        WaDensityRoot {
            Box(Modifier.fillMaxSize().background(waPalette.topBar)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    WaProfileTop(
                        name = contact.name,
                        phone = contact.phone,
                        about = contact.about,
                        avatar = { mod ->
                            Box(mod) {
                                if (!contact.avatarUri.isNullOrBlank()) {
                                    AsyncImage(model = contact.avatarUri, contentDescription = "${contact.name} profile photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                } else {
                                    WaDefaultAvatar(Modifier.fillMaxSize())
                                }
                            }
                        },
                        actions = listOf(
                            WaProfileAction("Voice", { onNotify("Voice calls are not connected. No call was placed.") }) {
                                Icon(Icons.Outlined.Call, null, tint = waPalette.icon, modifier = Modifier.size(70.px))
                            },
                            WaProfileAction("Video", { onNotify("Video calls are not connected. No call was placed.") }) {
                                Icon(Icons.Outlined.Videocam, null, tint = waPalette.icon, modifier = Modifier.size(76.px))
                            },
                            WaProfileAction("Pay", { onNotify("Payments are not available in this offline conversation editor.") }) {
                                WaRupeeIcon(waPalette.green)
                            },
                            WaProfileAction("Search", { showSearch = true }) {
                                Icon(Icons.Outlined.Search, null, tint = waPalette.icon, modifier = Modifier.size(67.px))
                            }
                        )
                    )
                    WaMediaHeading(count = attachments.size, onClick = { onNotify("${attachments.size} attachments in this chat") })
                    if (mediaVisible && media.isNotEmpty()) {
                        WaMediaStrip(media.mapNotNull { it.attachmentUri })
                        Spacer(Modifier.height(44.px))
                    } else {
                        Spacer(Modifier.height(24.px))
                    }
                    WaInfoRow(
                        title = "Manage storage",
                        subtitle = "${attachments.size} attachments · ${messages.size} messages saved locally",
                        bottomExtra = 32f,
                        iconDy = 6f,
                        onClick = { onNotify("${messages.size} messages · ${attachments.size} attachments stored on this device") }
                    ) { WaStorageIcon(waPalette.secondary) }
                    WaInfoRow(
                        title = "Notifications",
                        subtitle = if (notifications) null else "Muted",
                        onClick = {
                            notifications = !notifications
                            saveContact { it.copy(notificationsEnabled = notifications) }
                            onNotify(if (notifications) "Notifications on" else "Notifications muted")
                        }
                    ) { Icon(Icons.Outlined.Notifications, null, tint = waPalette.secondary, modifier = Modifier.size(66.px)) }
                    WaInfoRow(
                        title = "Media visibility",
                        subtitle = if (mediaVisible) null else "Hidden",
                        onClick = {
                            mediaVisible = !mediaVisible
                            saveContact { it.copy(mediaVisibility = mediaVisible) }
                            onNotify(if (mediaVisible) "Shared photos are shown" else "Shared photos are hidden")
                        }
                    ) { Icon(Icons.Outlined.Image, null, tint = waPalette.secondary, modifier = Modifier.size(66.px)) }
                    WaInfoRow(
                        title = "Encryption",
                        subtitle = "Messages and calls stay on this device. Nothing is transmitted.",
                        onClick = { onNotify("Whatsupp stores messages only in its local database.") }
                    ) { Icon(Icons.Outlined.Lock, null, tint = waPalette.secondary, modifier = Modifier.size(66.px)) }
                    WaInfoRow(
                        title = "Disappearing messages",
                        subtitle = if (disappearing) "On" else "Off",
                        onClick = {
                            disappearing = !disappearing
                            saveContact { it.copy(disappearingMessages = disappearing) }
                        }
                    ) { WaDisappearingIcon(waPalette.secondary) }
                    WaInfoRow(
                        title = "Chat lock",
                        subtitle = "Local UI preference only",
                        onClick = {
                            chatLock = !chatLock
                            saveContact { it.copy(chatLocked = chatLock) }
                        },
                        trailing = {
                            WaSwitch(
                                checked = chatLock,
                                onCheckedChange = { enabled -> chatLock = enabled; saveContact { it.copy(chatLocked = enabled) } }
                            )
                        }
                    ) { WaChatLockIcon(waPalette.secondary) }
                    WaInfoRow(
                        title = "Chat wallpaper",
                        subtitle = "Change the background for this conversation",
                        onClick = { onNotify("Open the conversation menu and choose Wallpaper.") }
                    ) { Icon(Icons.Outlined.Wallpaper, null, tint = waPalette.secondary, modifier = Modifier.size(66.px)) }
                    WaInfoRow(
                        title = "Pin chat",
                        subtitle = null,
                        onClick = {
                            pinned = !pinned
                            saveContact { it.copy(isPinned = pinned) }
                        },
                        trailing = {
                            WaSwitch(
                                checked = pinned,
                                onCheckedChange = { enabled -> pinned = enabled; saveContact { it.copy(isPinned = enabled) } }
                            )
                        }
                    ) { Icon(Icons.Outlined.PushPin, null, tint = waPalette.secondary, modifier = Modifier.size(66.px)) }
                    WaInfoRow(title = "Edit contact", subtitle = null, onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, null, tint = waPalette.green, modifier = Modifier.size(66.px))
                    }
                    Spacer(Modifier.height(120.px))
                }
                Box(Modifier.fillMaxWidth().height(TOP_BAR_HEIGHT.px)) {
                    HomeBarButton(65.5f, onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = waPalette.icon, modifier = Modifier.size(66.px))
                    }
                    HomeBarButton(1018.5f, { showInfoMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = waPalette.icon, modifier = Modifier.size(66.px))
                    }
                    Box(Modifier.align(Alignment.TopEnd)) {
                        androidx.compose.material3.DropdownMenu(expanded = showInfoMenu, onDismissRequest = { showInfoMenu = false }) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Edit contact") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = { showInfoMenu = false; onEdit() }
                            )
                        }
                    }
                }
            }
        }
    }
    if (showSearch) SearchMessagesDialog(messages = messages, contactName = contact.name, onDismiss = { showSearch = false })
}

@Composable
private fun SearchMessagesDialog(messages: List<MessageEntity>, contactName: String, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = messages.filter { query.isNotBlank() && it.body.contains(query, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search in chat") },
        text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search messages") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (query.isNotBlank() && matches.isEmpty()) Text("No matching messages", color = AppMuted, fontSize = 12.sp)
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(matches, key = { it.id }) { message ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                            Text("${if (message.outgoing) "You" else contactName} · ${ChatFormatting.time(message.timestamp)}", color = AppAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            WaEmojiText(ChatFormatting.preview(message.body, message.kind, message.extra), style = MaterialTheme.typography.bodyMedium.copy(color = AppText), emojiScale = 1.0f)
                        }
                        Divider(color = Color(0xFF27343A))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun ProfileAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).combinedClickable(onClick = onClick)) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(AppSurface), contentAlignment = Alignment.Center) { Icon(icon, null, tint = AppText, modifier = Modifier.size(25.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(label, color = AppText, fontSize = 12.sp)
    }
}

@Composable
private fun ProfileInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AppMuted, modifier = Modifier.size(25.dp))
        Spacer(Modifier.width(28.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = AppText, fontSize = 16.sp)
            if (subtitle.isNotBlank()) Text(subtitle, color = AppMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ProfileToggleRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AppMuted, modifier = Modifier.size(25.dp))
        Spacer(Modifier.width(28.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = AppText, fontSize = 16.sp)
            subtitle?.let { Text(it, color = AppMuted, fontSize = 12.sp) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsScreen(
    updateSummary: String,
    onOpenNotifications: () -> Unit,
    onOpenUpdates: () -> Unit,
    themeMode: String,
    defaultWallpaperUri: String?,
    myAvatarUri: String?,
    onMyAvatarChange: (String?) -> Unit,
    onThemeModeChange: (String) -> Unit,
    onDefaultWallpaperChange: (String?) -> Unit,
    onBack: () -> Unit,
    onManageContacts: () -> Unit,
    onClearData: () -> Unit
) {
    var showConfirm by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showChatsDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val profilePhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            onMyAvatarChange(uri.toString())
        }
    }
    val defaultWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            onDefaultWallpaperChange(uri.toString())
        }
    }
    Column(Modifier.fillMaxSize().background(AppBg)) {
        Row(Modifier.fillMaxWidth().height(58.dp).background(AppSurface2).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(62.dp).clip(CircleShape).background(Color(0xFF3B2920)), contentAlignment = Alignment.Center) { Text("W", color = Color(0xFFE7B18F), fontSize = 30.sp) }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Whatsupp", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text("Conversation editor · Local only", color = AppMuted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().background(AppSurface, RoundedCornerShape(16.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(58.dp).clip(CircleShape).background(AppSurface2), contentAlignment = Alignment.Center) {
                    if (!myAvatarUri.isNullOrBlank()) {
                        AsyncImage(
                            model = myAvatarUri,
                            contentDescription = "Your profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = AppMuted, modifier = Modifier.size(44.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("You", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (myAvatarUri.isNullOrBlank()) "Set a profile photo for your voice notes" else "Your profile photo", color = AppMuted, fontSize = 12.sp)
                }
                TextButton(onClick = {
                    profilePhotoPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(if (myAvatarUri.isNullOrBlank()) "Add" else "Change") }
                if (!myAvatarUri.isNullOrBlank()) {
                    IconButton(onClick = { onMyAvatarChange(null) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove profile photo", tint = AppMuted)
                    }
                }
            }
        }
        Divider(color = Color(0xFF27343A))
        ProfileInfoRow(Icons.Default.Contacts, "Contacts and chat profiles", "Create, import, edit or delete local contacts", onManageContacts)
        ProfileInfoRow(Icons.Default.Chat, "Chats", "Theme, chat wallpapers and saved history") { showChatsDialog = true }
        ProfileInfoRow(Icons.Default.Notifications, "Notifications", "Set up and pop up a demo notification on this phone", onOpenNotifications)
        ProfileInfoRow(Icons.Default.Update, "App updates", updateSummary, onOpenUpdates)
        ProfileInfoRow(Icons.Default.Shield, "Privacy and safety", "No messaging or calling. Internet is used only to check for app updates.") { }
        ProfileInfoRow(Icons.Default.Info, "About", "Conversation edits stay on this device") { }
        Spacer(Modifier.weight(1f))
        Button(onClick = { showConfirm = true }, modifier = Modifier.fillMaxWidth().padding(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B3030))) {
            Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text("Clear all local data")
        }
        Text("Whatsupp · Conversation composer", color = AppMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 20.dp))
    }
    if (showChatsDialog) {
        AlertDialog(
            onDismissRequest = { showChatsDialog = false },
            title = { Text("Chats") },
            text = {
                Column {
                    ProfileInfoRow(Icons.Default.Settings, "Theme", themeMode.replaceFirstChar { it.uppercase() }) {
                        showChatsDialog = false
                        showThemeDialog = true
                    }
                    ProfileInfoRow(
                        Icons.Default.Wallpaper,
                        "Chat wallpaper",
                        if (defaultWallpaperUri.isNullOrBlank()) "Choose a default background" else "Default background is set"
                    ) {
                        showChatsDialog = false
                        defaultWallpaperPicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    if (!defaultWallpaperUri.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                onDefaultWallpaperChange(null)
                                showChatsDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Remove default wallpaper") }
                    }
                    Text(
                        "Chat history and profiles are saved locally on this device.",
                        color = AppMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showChatsDialog = false }) { Text("Close") } }
        )
    }
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose theme") },
            text = {
                Column {
                    listOf("system" to "System default", "light" to "Light", "dark" to "Dark").forEach { (mode, label) ->
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(onClick = { onThemeModeChange(mode); showThemeDialog = false }).padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = themeMode == mode, onClick = { onThemeModeChange(mode); showThemeDialog = false })
                            Spacer(Modifier.width(10.dp))
                            Text(label, color = AppText)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } }
        )
    }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Clear everything?") },
            text = { Text("This permanently deletes all locally saved contacts and local messages from this app.") },
            confirmButton = { TextButton(onClick = { showConfirm = false; onClearData() }) { Text("Clear data", color = Color(0xFFFF7777)) } },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("Cancel") } }
        )
    }
}
