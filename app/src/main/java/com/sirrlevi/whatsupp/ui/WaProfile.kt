package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import coil.compose.AsyncImage

/*
 * Contact info screen pieces. Reference pixels measured on the 1080 px wide contact info screenshot, y counted from the
 * top of the app bar (screenshot y minus the 87 px status bar).
 */

internal class WaProfileAction(
    val label: String,
    val onClick: () -> Unit,
    val icon: @Composable () -> Unit
)

private const val PROFILE_TOP_HEIGHT = 889f

/** Big round photo, name, number, about line and the four round-cornered action buttons. */
@Composable
internal fun WaProfileTop(
    name: String,
    phone: String,
    about: String,
    avatar: @Composable (Modifier) -> Unit,
    actions: List<WaProfileAction>,
    modifier: Modifier = Modifier
) {
    val p = LocalWaPalette.current
    Box(modifier.fillMaxWidth().height(PROFILE_TOP_HEIGHT.px)) {
        avatar(Modifier.offset(x = 374.5.px, y = 33.px).size(331.px).clip(CircleShape))
        WaEmojiText(
            name,
            style = WaText.profileName.copy(color = p.text, textAlign = TextAlign.Center),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 60.px).paddingFromBaseline(top = 434.5.px)
        )
        if (phone.isNotBlank()) {
            BasicText(
                phone,
                style = WaText.profilePhone.copy(color = p.muted, textAlign = TextAlign.Center),
                maxLines = 1,
                modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 502f.px)
            )
        }
        if (about.isNotBlank()) {
            WaEmojiText(
                about,
                style = WaText.profileAbout.copy(color = p.muted, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 60.px).paddingFromBaseline(top = 581.5.px)
            )
        }
        actions.forEachIndexed { index, action ->
            Box(
                Modifier
                    .offset(x = (89f + 242f * index).px, y = 625.px)
                    .width(176.px)
                    .clickable(onClick = action.onClick)
            ) {
                Box(
                    Modifier.size(176.px, 132.px).clip(RoundedCornerShape(66.px)).background(p.chip),
                    contentAlignment = Alignment.Center
                ) { action.icon() }
                BasicText(
                    action.label,
                    style = WaText.profileActionLabel.copy(color = p.text, textAlign = TextAlign.Center),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 183.5.px)
                )
            }
        }
    }
}

/** "Media, links, and docs  11  >" */
@Composable
internal fun WaMediaHeading(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Box(modifier.fillMaxWidth().height(116.px).clickable(onClick = onClick)) {
        BasicText(
            "Media, links, and docs",
            style = WaText.profileSection.copy(color = p.muted),
            maxLines = 1,
            modifier = Modifier.padding(start = 44.px).paddingFromBaseline(top = 61.5.px)
        )
        BasicText(
            count.toString(),
            style = WaText.profileSection.copy(color = p.muted),
            maxLines = 1,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 130.px).paddingFromBaseline(top = 61.5.px)
        )
        Icon(
            Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = p.muted,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 42.px, top = 12.px).size(72.px)
        )
    }
}

/** Row of square photo tiles below the heading; the last one runs off the edge like in the reference. */
@Composable
internal fun WaMediaStrip(uris: List<String>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 46.px),
        horizontalArrangement = Arrangement.spacedBy(18.px)
    ) {
        uris.take(6).forEach { uri ->
            AsyncImage(
                model = uri,
                contentDescription = "Shared media",
                modifier = Modifier.size(273.px).clip(RoundedCornerShape(24.px)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

/**
 * One settings line: icon column centred on x 98.5, title from x 198, optional grey second line and an optional control
 * (like a switch) at the right edge. Vertical spacing follows the reference: a plain line is 154 px tall with the title
 * baseline 93.5 px below its top, a line with a second line puts the title baseline 97.5 px down, the second line 48 px
 * below that (40 px between wrapped lines) and 22.5 px of space after it. [bottomExtra] adds empty space below the row.
 */
@Composable
internal fun WaInfoRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bottomExtra: Float = 0f,
    iconDy: Float = 0f,
    trailing: (@Composable () -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    val p = LocalWaPalette.current
    val hasSub = !subtitle.isNullOrBlank()
    val baseline = if (hasSub) 97.5f else 93.5f
    val iconCentre = (if (hasSub) baseline else baseline - 16.5f) + iconDy
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 154.px)
                .clickable(onClick = onClick)
        ) {
            Box(Modifier.width(198.px).centredAt(iconCentre)) { icon() }
            // Both lines are positioned from the top of the row by baseline, so the spacing does not depend on font metrics.
            Box(Modifier.weight(1f).padding(end = if (trailing == null) 46.px else 20.px)) {
                BasicText(
                    title,
                    style = WaText.infoTitle.copy(color = p.text),
                    modifier = Modifier.paddingFromBaseline(top = baseline.px)
                )
                if (hasSub) {
                    BasicText(
                        subtitle.orEmpty(),
                        style = WaText.infoSubtitle.copy(color = p.muted),
                        modifier = Modifier.paddingFromBaseline(top = (baseline + 48f).px, bottom = 22.5.px)
                    )
                }
            }
            if (trailing != null) {
                Box(Modifier.padding(end = 44.px).centredAt(iconCentre + 1.5f, fillWidth = false)) { trailing() }
            }
        }
        if (bottomExtra > 0f) Spacer(Modifier.height(bottomExtra.px))
    }
}

/**
 * Takes no height of its own and puts its content's vertical centre [centre] reference pixels below the top of the
 * parent, so glyphs of different heights sit on the same line as the text.
 */
private fun Modifier.centredAt(centre: Float, fillWidth: Boolean = true): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
    val width = if (fillWidth && constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
    val y = (centre.px.roundToPx() - placeable.height / 2)
    layout(width, 0) { placeable.place((width - placeable.width) / 2, y) }
}
