package com.sirrlevi.whatsupp.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class WhatsAppEmoji(
    val unicode: String,
    val asset: String,
    val group: String,
    val subgroup: String,
    val name: String
)

private data class PreparedEmojiText(
    val annotated: AnnotatedString,
    val inlineAssets: Map<String, String>
)

internal object WhatsAppEmojiAssets {
    @Volatile private var cachedCatalog: List<WhatsAppEmoji>? = null
    private val imageCache = LruCache<String, ImageBitmap>(220)
    @Volatile private var indexedCatalog: List<WhatsAppEmoji>? = null
    @Volatile private var firstCodePointIndex: Map<Int, List<WhatsAppEmoji>>? = null

    fun indexCatalog(catalog: List<WhatsAppEmoji>): Map<Int, List<WhatsAppEmoji>> {
        firstCodePointIndex?.takeIf { indexedCatalog === catalog }?.let { return it }
        return synchronized(this) {
            firstCodePointIndex?.takeIf { indexedCatalog === catalog } ?: run {
                catalog.groupBy { it.unicode.codePointAt(0) }
                    .mapValues { (_, values) -> values.sortedByDescending { it.unicode.length } }
                    .also { index ->
                        indexedCatalog = catalog
                        firstCodePointIndex = index
                    }
            }
        }
    }

    /** The catalogue if it has been read already (no disk access), so emoji can be drawn on the very first frame. */
    fun peekCatalog(): List<WhatsAppEmoji>? = cachedCatalog

    fun loadCatalog(context: Context): List<WhatsAppEmoji> {
        cachedCatalog?.let { return it }
        return synchronized(this) {
            cachedCatalog?.let { return@synchronized it }
            val loaded = runCatching {
                val raw = context.assets.open("whatsapp_emoji/emoji_index.json")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(raw)
                val array = root.getJSONArray("emojis")
                buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        add(
                            WhatsAppEmoji(
                                unicode = item.getString("unicode"),
                                asset = item.getString("asset"),
                                group = item.optString("group", "Other"),
                                subgroup = item.optString("subgroup", "Other"),
                                name = item.optString("name", "")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
            cachedCatalog = loaded
            loaded
        }
    }

    /** The artwork if it has been decoded already (no disk access), so a bubble can draw it on its very first frame. */
    fun peekImage(asset: String): ImageBitmap? = imageCache.get(asset)

    fun loadImage(context: Context, asset: String): ImageBitmap? {
        imageCache.get(asset)?.let { return it }
        val decoded = runCatching {
            context.assets.open("whatsapp_emoji/$asset").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull() ?: return null
        imageCache.put(asset, decoded)
        return decoded
    }

    fun rememberRecent(context: Context, emoji: String) {
        val prefs = context.getSharedPreferences("whatsupp-emoji", Context.MODE_PRIVATE)
        val recent = prefs.getString("recent", "").orEmpty()
            .split('\u001F')
            .filter { it.isNotBlank() && it != emoji }
            .toMutableList()
        recent.add(0, emoji)
        prefs.edit().putString("recent", recent.take(36).joinToString("\u001F")).apply()
    }

    fun readRecent(context: Context): List<String> =
        context.getSharedPreferences("whatsupp-emoji", Context.MODE_PRIVATE)
            .getString("recent", "").orEmpty()
            .split('\u001F')
            .filter { it.isNotBlank() }
}

@Composable
internal fun rememberWhatsAppEmojiCatalog(): List<WhatsAppEmoji> {
    val context = LocalContext.current.applicationContext
    // Seeded from the cache: once the catalogue has been read, every text shows its artwork on its first frame
    // instead of drawing the system emoji for a frame and then jumping to the WhatsApp artwork.
    val catalog by produceState(initialValue = WhatsAppEmojiAssets.peekCatalog().orEmpty(), key1 = context) {
        if (value.isEmpty()) value = withContext(Dispatchers.IO) { WhatsAppEmojiAssets.loadCatalog(context) }
    }
    return catalog
}

/** One emoji artwork inside a text: [start] until [end] are UTF-16 offsets into the text. */
internal data class EmojiSpan(val start: Int, val end: Int, val asset: String)

internal fun findEmojiSpans(text: String, candidatesByFirstCodePoint: Map<Int, List<WhatsAppEmoji>>): List<EmojiSpan> {
    if (candidatesByFirstCodePoint.isEmpty()) return emptyList()
    val found = ArrayList<EmojiSpan>()
    var offset = 0
    while (offset < text.length) {
        val codePoint = text.codePointAt(offset)
        val match = candidatesByFirstCodePoint[codePoint]?.firstOrNull { text.startsWith(it.unicode, offset) }
        if (match != null) {
            found.add(EmojiSpan(offset, offset + match.unicode.length, match.asset))
            offset += match.unicode.length
        } else {
            offset += Character.charCount(codePoint)
        }
    }
    return found
}

@Composable
internal fun rememberEmojiSpans(text: String): List<EmojiSpan> {
    val catalog = rememberWhatsAppEmojiCatalog()
    val index = remember(catalog) { WhatsAppEmojiAssets.indexCatalog(catalog) }
    return remember(text, index) { findEmojiSpans(text, index) }
}

/** Artwork of the given emoji, keyed by asset name. Anything already decoded is there on the first frame. */
@Composable
internal fun rememberEmojiBitmaps(spans: List<EmojiSpan>): State<Map<String, ImageBitmap>> {
    val context = LocalContext.current.applicationContext
    val assets = remember(spans) { spans.map { it.asset }.distinct() }
    val ready = remember(assets) { assets.mapNotNull { a -> WhatsAppEmojiAssets.peekImage(a)?.let { a to it } }.toMap() }
    return produceState(initialValue = ready, assets) {
        value = ready
        if (assets.isNotEmpty() && ready.size < assets.size) {
            value = withContext(Dispatchers.IO) {
                buildMap { for (a in assets) WhatsAppEmojiAssets.loadImage(context, a)?.let { put(a, it) } }
            }
        }
    }
}

/**
 * Renders WhatsApp emoji artwork inline while leaving ordinary text untouched.
 * The normal Android emoji fallback remains available if the asset pack is absent.
 */
@Composable
internal fun WaEmojiText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    emojiScale: Float = 1.08f,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val context = LocalContext.current.applicationContext
    val catalog = rememberWhatsAppEmojiCatalog()
    val candidatesByFirstCodePoint = remember(catalog) {
        WhatsAppEmojiAssets.indexCatalog(catalog)
    }
    val prepared = remember(text, candidatesByFirstCodePoint) {
        prepareEmojiText(text, candidatesByFirstCodePoint)
    }
    if (prepared.inlineAssets.isEmpty()) {
        BasicText(text = text, modifier = modifier, style = style, maxLines = maxLines, overflow = overflow)
    } else {
        val fontSize = if (style.fontSize == TextUnit.Unspecified) 16f else style.fontSize.value
        val size = (fontSize * emojiScale).sp
        val inlineContent = remember(prepared, size) {
            prepared.inlineAssets.mapValues { (_, asset) ->
                InlineTextContent(
                    placeholder = Placeholder(
                        width = size,
                        height = size,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                    )
                ) { alternateText ->
                    val bitmap by produceState<ImageBitmap?>(initialValue = WhatsAppEmojiAssets.peekImage(asset), asset) {
                        if (value == null) {
                            value = withContext(Dispatchers.IO) { WhatsAppEmojiAssets.loadImage(context, asset) }
                        }
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap!!,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        BasicText(alternateText)
                    }
                }
            }
        }
        BasicText(
            text = prepared.annotated,
            modifier = modifier,
            style = style,
            maxLines = maxLines,
            overflow = overflow,
            inlineContent = inlineContent
        )
    }
}

private fun prepareEmojiText(
    text: String,
    candidatesByFirstCodePoint: Map<Int, List<WhatsAppEmoji>>
): PreparedEmojiText {
    val files = LinkedHashMap<String, String>()
    val idsByAsset = HashMap<String, String>()
    val annotated = buildAnnotatedString {
        var offset = 0
        var nextId = 0
        while (offset < text.length) {
            val codePoint = text.codePointAt(offset)
            val match = candidatesByFirstCodePoint[codePoint]
                ?.firstOrNull { text.startsWith(it.unicode, offset) }
            if (match != null) {
                val id = idsByAsset.getOrPut(match.asset) {
                    "wa_emoji_${nextId++}".also { files[it] = match.asset }
                }
                appendInlineContent(id, match.unicode)
                offset += match.unicode.length
            } else {
                val count = Character.charCount(codePoint)
                append(text.substring(offset, (offset + count).coerceAtMost(text.length)))
                offset += count
            }
        }
    }
    return PreparedEmojiText(annotated, files)
}

@Composable
internal fun WaEmojiAssetImage(
    emoji: WhatsAppEmoji,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState<ImageBitmap?>(initialValue = WhatsAppEmojiAssets.peekImage(emoji.asset), emoji.asset) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { WhatsAppEmojiAssets.loadImage(context, emoji.asset) }
        }
    }
    if (bitmap != null) {
        Image(bitmap = bitmap!!, contentDescription = emoji.name, modifier = modifier)
    } else {
        BasicText(emoji.unicode, modifier = modifier)
    }
}

@Composable
internal fun WhatsAppEmojiPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    val catalog = rememberWhatsAppEmojiCatalog()
    val byUnicode = remember(catalog) { catalog.associateBy { it.unicode } }
    val categories = listOf(
        "Recent",
        "Smileys & Emotion",
        "People & Body",
        "Animals & Nature",
        "Food & Drink",
        "Travel & Places",
        "Activities",
        "Objects",
        "Symbols",
        "Flags"
    )
    var selectedCategory by remember { mutableStateOf("Smileys & Emotion") }
    var search by remember { mutableStateOf("") }
    val recent = remember(catalog) { WhatsAppEmojiAssets.readRecent(context).mapNotNull { byUnicode[it] } }
    val visible = remember(catalog, selectedCategory, search, recent) {
        val source = if (search.isNotBlank()) {
            catalog
        } else if (selectedCategory == "Recent") {
            recent
        } else {
            catalog.filter { it.group == selectedCategory }
        }
        if (search.isBlank()) source
        else source.filter {
            it.name.contains(search, ignoreCase = true) ||
                it.unicode.contains(search) ||
                it.subgroup.contains(search, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).height(570.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Emoji", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "WhatsApp artwork · Emoji 17.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search emoji") }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category && search.isBlank(),
                            onClick = { selectedCategory = category; search = "" },
                            label = { Text(category) }
                        )
                    }
                }
                if (catalog.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Emoji pack is not available in this build.")
                    }
                } else if (visible.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No matching emoji")
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(8),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(visible, key = { it.asset }) { emoji ->
                            Box(
                                modifier = Modifier.aspectRatio(1f).clickable {
                                    WhatsAppEmojiAssets.rememberRecent(context, emoji.unicode)
                                    onSelect(emoji.unicode)
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                WaEmojiAssetImage(emoji, Modifier.size(31.dp))
                            }
                        }
                    }
                }
                Text(
                    "${visible.size} emoji",
                    modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
