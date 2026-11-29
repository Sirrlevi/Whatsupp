package com.sirrlevi.whatsupp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip

/** The "replying to" card that sits above the message box while a reply is being written. */
@Composable
internal fun WaReplyPreview(quote: WaQuote, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalWaPalette.current
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = 21.px, end = 21.px, bottom = 10.px)
            .background(p.pill, RoundedCornerShape(40.px))
            .padding(14.px)
    ) {
        WaQuote(quote, false, Modifier.fillMaxWidth())
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(10.px)
                .size(52.px)
                .clip(CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = p.secondary, modifier = Modifier.size(38.px))
        }
    }
}
