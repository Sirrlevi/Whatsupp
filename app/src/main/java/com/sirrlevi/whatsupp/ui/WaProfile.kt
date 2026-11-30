package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
        BasicText(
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
            BasicText(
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
 * (like a switch) at the right edge.
 */
@Composable
internal fun WaInfoRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    val p = LocalWaPalette.current
    Row(
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 154.px)
            .clickable(onClick = onClick)
            .padding(vertical = 52.px),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(198.px), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.weight(1f).padding(end = if (trailing == null) 46.px else 20.px)) {
            BasicText(title, style = WaText.infoTitle.copy(color = p.text))
            if (!subtitle.isNullOrBlank()) {
                BasicText(subtitle, style = WaText.infoSubtitle.copy(color = p.muted))
            }
        }
        if (trailing != null) {
            Box(Modifier.padding(end = 46.px)) { trailing() }
        }
    }
}
