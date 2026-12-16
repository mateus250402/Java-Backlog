package com.gamesbacklog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The card's bottom band in the platform colour (grey when unplayed). */
@Composable
fun PlatformBorder(@Suppress("UNUSED_PARAMETER") platform: String, colors: PlatformColors, @Suppress("UNUSED_PARAMETER") colored: Boolean, height: Dp = 6.dp) {
    Box(Modifier.fillMaxWidth().height(height).background(colors.border))
}
