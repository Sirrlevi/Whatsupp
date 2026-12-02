package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow

/*
 * Chat list screen pieces. Every number is a reference pixel measured on the 1080 px wide chat list screenshot, with
 * y counted from the top of the app bar (the status bar of the screenshot is 87 px high and not part of the app).
 */

internal const val HOME_NAV_HEIGHT = 197f
private const val ROW_HEIGHT = 208.75f

/** A tap target centred on [cx] (reference x) in a bar that is [TOP_BAR_HEIGHT] high. */
@Composable
internal fun HomeBarButton(cx: Float, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .offset(x = (cx - 60f).px)
            .size(120.px, TOP_BAR_HEIGHT.px)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/**
 * App bar of the chat list: the big app name on the left, then payment, camera and menu icons. When [showBack] is on
 * (the archived list) a back arrow and a smaller title are shown instead.
 */
@Composable
internal fun WaHomeHeader(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    onRupee: () -> Unit,
    onCamera: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    menu: @Composable () -> Unit = {}
) {
    val p = LocalWaPalette.current
    Box(modifier.fillMaxWidth().height(TOP_BAR_HEIGHT.px).background(p.topBar)) {
        if (showBack) {
            HomeBarButton(65.5f, onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = p.icon, modifier = Modifier.size(66.px))
            }
            BasicText(
                title,
                style = WaText.archivedTitle.copy(color = p.text),
                maxLines = 1,
                modifier = Modifier.offset(x = 143.px).paddingFromBaseline(top = 98.px)
            )
        } else {
            BasicText(
                title,
                style = WaText.homeTitle.copy(color = p.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset(x = 42.px).width(660.px).paddingFromBaseline(top = 101.px)
            )
            HomeBarButton(770.5f, onRupee) { WaRupeeIcon(p.icon) }
            HomeBarButton(902.5f, onCamera) { WaCameraIcon(p.icon) }
        }
        HomeBarButton(1018.5f, onMore) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = p.icon, modifier = Modifier.size(66.px))
        }
        Box(Modifier.align(Alignment.TopEnd)) { menu() }
    }
}

/**
 * App bar while chats are selected in the chat list (long press): back arrow, how many are selected and the buttons
 * that act on all of them, delete next to archive (or unarchive when the archived list is open).
 */
@Composable
internal fun WaSelectionHeader(
    count: Int,
    archiveLabel: String,
    unarchive: Boolean,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWaPalette.current
    Box(modifier.fillMaxWidth().height(TOP_BAR_HEIGHT.px).background(p.topBar)) {
        HomeBarButton(65.5f, onClose) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel selection", tint = p.icon, modifier = Modifier.size(66.px))
        }
        BasicText(
            count.toString(),
            style = WaText.archivedTitle.copy(color = p.text),
            maxLines = 1,
            modifier = Modifier.offset(x = 143.px).paddingFromBaseline(top = 98.px)
        )
        HomeBarButton(786f, onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Delete chat", tint = p.icon, modifier = Modifier.size(66.px))
        }
        HomeBarButton(918f, onArchive) {
            Icon(
                if (unarchive) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                contentDescription = archiveLabel,
                tint = p.icon,
                modifier = Modifier.size(66.px)
            )
        }
    }
}

/** Rounded search box under the app bar. */
@Composable
internal fun WaSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val p = LocalWaPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 33.px, end = 34.px)
            .height(132.px)
            .background(p.searchPill, RoundedCornerShape(66.px))
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = p.muted,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = 64.5.px).size(67.px)
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = WaText.searchHint.copy(color = p.text),
            cursorBrush = SolidColor(p.green),
            modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 155.px, end = 110.px),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        BasicText(placeholder, style = WaText.searchHint.copy(color = p.muted), maxLines = 1)
                    }
                    inner()
                }
            }
        )
        if (value.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.CenterEnd).padding(end = 18.px).size(84.px).clip(CircleShape).clickable { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = p.muted, modifier = Modifier.size(50.px))
            }
        }
    }
}

internal class WaChipSpec(
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
    val count: String? = null
)

/** Filter chips (All, Unread, Favorites ...) followed by a round "+" chip. */
@Composable
internal fun WaChipRow(chips: List<WaChipSpec>, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 45.px, end = 30.px),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.px),
        verticalAlignment = Alignment.CenterVertically
    ) {
        chips.forEach { chip ->
            val shape = RoundedCornerShape(43.px)
            val fill = if (chip.selected) p.chipSelectedBg else Color.Transparent
            val border = if (chip.selected) p.chipSelectedBg else p.chip
            val textColor = if (chip.selected) p.chipSelectedText else p.muted
            Row(
                Modifier
                    .height(86.px)
                    .clip(shape)
                    .background(fill)
                    .border(3.px, border, shape)
                    .clickable(onClick = chip.onClick)
                    .padding(horizontal = 33.px),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(chip.label, style = WaText.chipLabel.copy(color = textColor), maxLines = 1)
                if (chip.count != null) {
                    Spacer(Modifier.width(17.px))
                    BasicText(chip.count, style = WaText.chipCount.copy(color = textColor), maxLines = 1)
                }
            }
        }
        val shape = RoundedCornerShape(43.px)
        Box(
            Modifier
                .size(93.px, 86.px)
                .clip(shape)
                .border(3.px, p.chip, shape)
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add", tint = p.muted, modifier = Modifier.size(56.px))
        }
    }
}

/** "Archived" line above the chats, with the number of archived chats at the right when there are some. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WaArchivedRow(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Box(modifier.fillMaxWidth().height(134.px).combinedClickable(onClick = onClick)) {
        Icon(
            Icons.Outlined.Archive,
            contentDescription = null,
            tint = p.muted,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = 65.5.px).size(66.px)
        )
        BasicText(
            "Archived",
            style = WaText.archivedRow.copy(color = p.muted),
            maxLines = 1,
            modifier = Modifier.padding(start = 198.px).paddingFromBaseline(top = 80.5.px)
        )
        if (count > 0) {
            BasicText(
                count.toString(),
                style = WaText.listTime.copy(color = p.muted),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 46.px).paddingFromBaseline(top = 78.px)
            )
        }
    }
}

/** Brown round placeholder with a simple head-and-shoulders figure, for contacts without a photo. */
@Composable
internal fun WaDefaultAvatar(modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Canvas(modifier) {
        val d = size.minDimension
        val k = d / 132f
        drawCircle(p.avatarBg, radius = d / 2f)
        // head 22 px, body 41 x 15 px, measured on a 132 px avatar (silhouette box 41 x 41, centred)
        drawCircle(p.avatarFg, radius = 11f * k, center = Offset(d / 2f, (66f - 20.5f + 11f) * k))
        val bodyTop = (66f - 20.5f + 26f) * k
        val body = Path().apply {
            val left = (66f - 20.5f) * k
            val right = (66f + 20.5f) * k
            val bottom = (66f + 20.5f) * k
            val r = 12f * k
            moveTo(left, bottom)
            lineTo(left, bodyTop + r)
            quadraticTo(left, bodyTop, left + r, bodyTop)
            lineTo(right - r, bodyTop)
            quadraticTo(right, bodyTop, right, bodyTop + r)
            lineTo(right, bottom)
            close()
        }
        drawPath(body, p.avatarFg)
    }
}

/** One conversation line of the chat list. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WaChatRow(
    name: String,
    time: String,
    preview: String,
    outgoing: Boolean,
    status: String,
    unread: Boolean,
    pinned: Boolean,
    avatar: @Composable (Modifier) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val p = LocalWaPalette.current
    Box(
        modifier.fillMaxWidth().height(ROW_HEIGHT.px)
            .then(if (selected) Modifier.background(p.green.copy(alpha = 0.16f)) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        avatar(Modifier.offset(x = 33.px, y = 38.5.px).size(132.px).clip(CircleShape))
        if (selected) {
            Box(
                Modifier.offset(x = 119.px, y = 112.px).size(56.px).background(p.green, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = p.onGreen, modifier = Modifier.size(38.px))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 198.px, end = 46.px)) {
            WaEmojiText(
                name,
                style = WaText.listName.copy(color = p.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).paddingFromBaseline(top = 88.5.px)
            )
            Spacer(Modifier.width(20.px))
            BasicText(
                time,
                style = WaText.listTime.copy(color = if (unread) p.green else p.muted),
                maxLines = 1,
                modifier = Modifier.paddingFromBaseline(top = 83.5.px)
            )
        }
        Row(Modifier.fillMaxWidth().padding(start = 198.px, end = if (unread) 143.px else 72.px)) {
            if (outgoing) {
                WaTicks(
                    status = status,
                    color = if (status == "READ") p.tickRead else p.muted,
                    modifier = Modifier.padding(start = 2.px, top = 116.px)
                )
                Spacer(Modifier.width(14.px))
            }
            WaEmojiText(
                preview,
                style = WaText.listPreview.copy(color = p.muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).paddingFromBaseline(top = 143.5.px)
            )
        }
        if (unread) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-45).px, y = 104.px)
                    .size(55.px)
                    .background(p.green, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                BasicText("1", style = WaText.badge.copy(color = p.onGreen))
            }
        } else if (pinned) {
            Icon(
                Icons.Filled.PushPin,
                contentDescription = "Pinned",
                tint = p.muted,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-44).px, y = 113.px).size(36.px)
            )
        }
    }
}

/** Bubble with a folded corner at the top left: the "chats" and "new chat" glyph. */
private fun DrawScope.drawChatBubble(color: Color, scale: Float, left: Float, top: Float) {
    val path = Path().apply {
        fun x(v: Float) = left + v * scale
        fun y(v: Float) = top + v * scale
        moveTo(x(0f), y(0f))
        lineTo(x(52f), y(0f))
        quadraticTo(x(60f), y(0f), x(60f), y(8f))
        lineTo(x(60f), y(36f))
        quadraticTo(x(60f), y(44f), x(52f), y(44f))
        lineTo(x(16f), y(44f))
        quadraticTo(x(8f), y(44f), x(8f), y(36f))
        lineTo(x(8f), y(14f))
        close()
    }
    drawPath(path, color)
}

@Composable
private fun NavChatsIcon(color: Color, bar: Color) {
    Canvas(Modifier.size(60.px, 44.px)) {
        val s = size.width / 60f
        drawChatBubble(color, s, 0f, 0f)
        val stroke = 5.5f * s
        drawLine(bar, Offset(21f * s, 17f * s), Offset(47f * s, 17f * s), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(bar, Offset(21f * s, 28f * s), Offset(39f * s, 28f * s), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun NavUpdatesIcon(color: Color) {
    Canvas(Modifier.size(56.px, 56.px)) {
        val s = size.width / 56f
        val stroke = Stroke(5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color, radius = 22f * s, center = Offset(30f * s, 26f * s), style = stroke)
        drawCircle(color, radius = 10f * s, center = Offset(30f * s, 26f * s), style = stroke)
        val tail = Path().apply {
            moveTo(10f * s, 42f * s)
            lineTo(4f * s, 52f * s)
            lineTo(15f * s, 48.5f * s)
        }
        drawPath(tail, color, style = stroke)
    }
}

/** Icon and label of one bottom tab. The selected tab has a pill behind the icon. */
@Composable
internal fun WaBottomNav(
    selectedIndex: Int,
    chatsBadge: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWaPalette.current
    val labels = listOf("Chats", "Updates", "Communities", "Calls")
    Box(modifier.fillMaxWidth().height(HOME_NAV_HEIGHT.px).background(p.topBar)) {
        Box(Modifier.fillMaxWidth().height(1.px).background(p.divider))
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            labels.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(index) }
                ) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = 33.px)
                            .size(176.px, 88.px)
                            .clip(CircleShape)
                            .background(if (selected) p.chipSelectedBg else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        val tint = if (selected) p.chipSelectedText else p.icon
                        when (index) {
                            0 -> NavChatsIcon(tint, if (selected) p.chipSelectedBg else p.topBar)
                            1 -> NavUpdatesIcon(tint)
                            2 -> Icon(Icons.Outlined.Groups, contentDescription = null, tint = tint, modifier = Modifier.size(72.px))
                            else -> Icon(Icons.Outlined.Call, contentDescription = null, tint = tint, modifier = Modifier.size(66.px))
                        }
                        if (index == 0 && chatsBadge > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-12).px, y = 2.px)
                                    .height(39.px)
                                    .defaultMinSize(minWidth = 39.px)
                                    .background(p.green, RoundedCornerShape(20.px))
                                    .padding(horizontal = 10.px),
                                contentAlignment = Alignment.Center
                            ) {
                                BasicText(if (chatsBadge > 99) "99+" else chatsBadge.toString(), style = WaText.navBadge.copy(color = p.onGreen), maxLines = 1)
                            }
                        }
                    }
                    BasicText(
                        label,
                        style = WaText.navLabel.copy(color = p.text),
                        maxLines = 1,
                        modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 177.px)
                    )
                }
            }
        }
    }
}

/** Large green rounded square at the bottom right that starts a new chat. */
@Composable
internal fun WaNewChatFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Box(
        modifier.size(154.px).clip(RoundedCornerShape(44.px)).background(p.green).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(60.px, 44.px)) {
            val s = size.width / 60f
            drawChatBubble(p.onGreen, s, 0f, 0f)
            val stroke = 5.5f * s
            drawLine(p.green, Offset(34f * s, 14.5f * s), Offset(34f * s, 33.5f * s), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(p.green, Offset(24.5f * s, 24f * s), Offset(43.5f * s, 24f * s), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}
