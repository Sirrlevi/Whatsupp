package com.sirrlevi.whatsupp.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.gif.GifDecoder
import com.sirrlevi.whatsupp.media.GiphyApi
import com.sirrlevi.whatsupp.media.GiphyMediaItem
import com.sirrlevi.whatsupp.media.GiphySection
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class WaMediaTab { EMOJI, GIF, STICKER }

/** One process-wide Coil loader with animated GIF decoding for GIPHY and saved sticker files. */
internal object WaAnimatedImageLoader {
    @Volatile private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .components { add(GifDecoder.Factory()) }
                .crossfade(true)
                .build()
                .also { instance = it }
        }
    }
}

@Composable
internal fun WaMediaPickerSheet(
    onDismiss: () -> Unit,
    onEmoji: (String) -> Unit,
    onSelectGiphy: (GiphyMediaItem, Boolean) -> Unit,
    onUseLocalSticker: (String) -> Unit,
    onCreateSticker: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(WaMediaTab.EMOJI) }
    var search by remember { mutableStateOf("") }
    var gifKey by remember { mutableStateOf(GiphyApi.readKey(context, GiphySection.GIFS)) }
    var stickerKey by remember { mutableStateOf(GiphyApi.readKey(context, GiphySection.STICKERS)) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<GiphyMediaItem>>(emptyList()) }
    var recentEmojis by remember { mutableStateOf(WhatsAppEmojiAssets.readRecent(context)) }

    val catalog = rememberWhatsAppEmojiCatalog()
    val byUnicode = remember(catalog) { catalog.associateBy { it.unicode } }
    val categories = listOf(
        "Recent", "Smileys & Emotion", "People & Body", "Animals & Nature",
        "Food & Drink", "Travel & Places", "Activities", "Objects", "Symbols", "Flags"
    )
    var emojiCategory by remember { mutableStateOf("Recent") }
    val visibleEmojis = remember(catalog, search, emojiCategory, recentEmojis) {
        val source = when {
            search.isNotBlank() -> catalog
            emojiCategory == "Recent" -> recentEmojis.mapNotNull { byUnicode[it] }
            else -> catalog.filter { it.group == emojiCategory }
        }
        if (search.isBlank()) source else source.filter {
            it.name.contains(search, ignoreCase = true) ||
                it.subgroup.contains(search, ignoreCase = true) ||
                it.unicode.contains(search)
        }
    }
    val localStickers = remember(context, refreshLocal) {
        File(context.filesDir, "stickers").listFiles()
            ?.filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
    }
    var keyRevision by remember { mutableStateOf(0) }
    val section = if (tab == WaMediaTab.STICKER) GiphySection.STICKERS else GiphySection.GIFS
    val storedGifKey = remember(context, keyRevision) { GiphyApi.readKey(context, GiphySection.GIFS) }
    val storedStickerKey = remember(context, keyRevision) { GiphyApi.readKey(context, GiphySection.STICKERS) }
    val activeKey = if (section == GiphySection.GIFS) storedGifKey else storedStickerKey

    LaunchedEffect(tab, search, activeKey) {
        if (tab == WaMediaTab.EMOJI || activeKey.isBlank()) {
            results = emptyList()
            loading = false
            error = null
        } else {
            delay(450)
            loading = true
            error = null
            try {
                results = GiphyApi.fetch(context, section, search, 0)
            } catch (failure: Exception) {
                results = emptyList()
                error = failure.message ?: "Could not load GIPHY results."
            } finally {
                loading = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 390.dp, max = 590.dp),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = Color(0xFF11181C),
                tonalElevation = 8.dp
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    Box(
                        Modifier.align(Alignment.CenterHorizontally)
                            .padding(top = 9.dp, bottom = 10.dp)
                            .width(38.dp).height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF778187))
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FilterChip(
                            selected = tab == WaMediaTab.EMOJI,
                            onClick = { tab = WaMediaTab.EMOJI; search = "" },
                            label = { Icon(Icons.Outlined.EmojiEmotions, contentDescription = "Emoji", modifier = Modifier.size(22.dp)) }
                        )
                        FilterChip(
                            selected = tab == WaMediaTab.GIF,
                            onClick = { tab = WaMediaTab.GIF; search = "" },
                            label = { Text("GIF", fontWeight = FontWeight.Bold) }
                        )
                        FilterChip(
                            selected = tab == WaMediaTab.STICKER,
                            onClick = { tab = WaMediaTab.STICKER; search = "" },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Image, null, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Stickers")
                                }
                            }
                        )
                        TextButton(onClick = onDismiss) { Text("Close", color = Color(0xFFB4C0C5)) }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it.take(50) },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = {
                            Text(
                                when (tab) {
                                    WaMediaTab.EMOJI -> "Search emoji"
                                    WaMediaTab.GIF -> "Search GIFs"
                                    WaMediaTab.STICKER -> "Search stickers"
                                }
                            )
                        }
                    )

                    when (tab) {
                        WaMediaTab.EMOJI -> {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                categories.forEach { category ->
                                    FilterChip(
                                        selected = emojiCategory == category && search.isBlank(),
                                        onClick = { emojiCategory = category; search = "" },
                                        label = { Text(category, maxLines = 1) }
                                    )
                                }
                            }
                            if (catalog.isEmpty()) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text("Emoji artwork is not ready in this build.", color = Color.White)
                                }
                            } else if (visibleEmojis.isEmpty()) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text("No matching emoji", color = Color.White)
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(8),
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    items(visibleEmojis, key = { it.asset }) { emoji ->
                                        Box(
                                            Modifier.aspectRatio(1f).clickable {
                                                WhatsAppEmojiAssets.rememberRecent(context, emoji.unicode)
                                                recentEmojis = (listOf(emoji.unicode) + recentEmojis.filterNot { it == emoji.unicode }).take(36)
                                                onEmoji(emoji.unicode)
                                            },
                                            contentAlignment = Alignment.Center
                                        ) { WaEmojiAssetImage(emoji, Modifier.size(31.dp)) }
                                    }
                                }
                            }
                        }

                        WaMediaTab.GIF -> {
                            if (activeKey.isBlank()) {
                                GiphyKeySetupPanel(
                                    gifKey = gifKey,
                                    stickerKey = stickerKey,
                                    onGifKey = { gifKey = it },
                                    onStickerKey = { stickerKey = it },
                                    onSave = {
                                        GiphyApi.saveKey(context, GiphySection.GIFS, gifKey)
                                        GiphyApi.saveKey(context, GiphySection.STICKERS, stickerKey)
                                        keyRevision++
                                    }
                                )
                            } else {
                                GiphyResultsGrid(
                                    items = results,
                                    loading = loading,
                                    error = error,
                                    context = context,
                                    emptyText = if (search.isBlank()) "No trending GIFs right now." else "No GIFs found. Try another search.",
                                    onSelect = { item -> onSelectGiphy(item, false) }
                                )
                            }
                            Text("Powered by GIPHY", color = Color(0xFFB4C0C5), style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End).padding(vertical = 7.dp))
                        }

                        WaMediaTab.STICKER -> {
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("My stickers", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Your saved photo cutouts", color = Color(0xFF9BA7AD), style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = onCreateSticker,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FAD70))
                                ) { Text("Create sticker", color = Color.White) }
                            }
                            if (localStickers.isEmpty()) {
                                Text("Create a sticker from a photo. The cutout is made on this device.", color = Color(0xFF9BA7AD), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 7.dp))
                            } else {
                                Row(
                                    Modifier.fillMaxWidth().height(92.dp).horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    localStickers.forEach { file ->
                                        AsyncImage(
                                            model = file,
                                            imageLoader = WaAnimatedImageLoader.get(context),
                                            contentDescription = "Saved sticker",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(82.dp).clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF20292E))
                                                .clickable { onUseLocalSticker(Uri.fromFile(file).toString()) }
                                                .padding(5.dp)
                                        )
                                    }
                                }
                            }

                            if (activeKey.isBlank()) {
                                GiphyKeySetupPanel(
                                    gifKey = gifKey,
                                    stickerKey = stickerKey,
                                    onGifKey = { gifKey = it },
                                    onStickerKey = { stickerKey = it },
                                    onSave = {
                                        GiphyApi.saveKey(context, GiphySection.GIFS, gifKey)
                                        GiphyApi.saveKey(context, GiphySection.STICKERS, stickerKey)
                                        keyRevision++
                                    }
                                )
                            } else {
                                Text(
                                    if (search.isBlank()) "Explore stickers" else "Sticker results",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                                GiphyResultsGrid(
                                    items = results,
                                    loading = loading,
                                    error = error,
                                    context = context,
                                    emptyText = if (search.isBlank()) "No trending stickers right now." else "No stickers found. Try another search.",
                                    stickerMode = true,
                                    onSelect = { item -> onSelectGiphy(item, true) }
                                )
                            }
                            Text("Powered by GIPHY", color = Color(0xFFB4C0C5), style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End).padding(vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.GiphyResultsGrid(
    items: List<GiphyMediaItem>,
    loading: Boolean,
    error: String?,
    context: Context,
    emptyText: String,
    stickerMode: Boolean = false,
    onSelect: (GiphyMediaItem) -> Unit
) {
    if (loading && items.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(color = Color(0xFF20C879))
        }
        return
    }
    if (error != null && items.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(error, color = Color(0xFFFFB4AB), modifier = Modifier.padding(18.dp))
        }
        return
    }
    if (items.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(emptyText, color = Color(0xFF9BA7AD))
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        items(items, key = { it.id }) { item ->
            LaunchedEffect(item.id) { GiphyApi.track(context, item.analyticsOnLoad) }
            AsyncImage(
                model = item.previewUrl,
                imageLoader = WaAnimatedImageLoader.get(context),
                contentDescription = item.title,
                contentScale = if (stickerMode) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(if (stickerMode) 1.08f else 1.25f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (stickerMode) Color(0xFF20292E) else Color(0xFF242D32))
                    .clickable { onSelect(item) }
                    .padding(if (stickerMode) 5.dp else 0.dp)
            )
        }
    }
}

@Composable
private fun ColumnScope.GiphyKeySetupPanel(
    gifKey: String,
    stickerKey: String,
    onGifKey: (String) -> Unit,
    onStickerKey: (String) -> Unit,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().weight(1f).padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("Connect GIPHY", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "GIPHY needs two free beta API keys: one for the GIF tab and a separate one for stickers. Beta access is limited to 100 API calls per hour per key.",
            color = Color(0xFFB4C0C5),
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value = gifKey,
            onValueChange = onGifKey,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("GIF API key") }
        )
        OutlinedTextField(
            value = stickerKey,
            onValueChange = onStickerKey,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Sticker API key") }
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FAD70))
            ) { Text("Save keys", color = Color.White) }
            TextButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://developers.giphy.com/dashboard/")))
                }
            }) { Text("Get free beta keys", color = Color(0xFF63D69B)) }
        }
    }
}
