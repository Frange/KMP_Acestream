package com.frange.zigurat.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun VideoPlayer(
    url: String,
    initialBufferSeconds: Int,
    onBufferChanged: (Int) -> Unit,
    onToggleFullScreen: () -> Unit,
    onFirstFrame: () -> Unit,
    onProblem: () -> Unit,
    startMuted: Boolean,
    showFullscreen: Boolean,
    onHealth: (PlayerHealth) -> Unit,
    onStop: (() -> Unit)?,
    modifier: Modifier
) {
    AndroidVideoPlayer(url, onToggleFullScreen, onFirstFrame, onProblem, startMuted, showFullscreen, onHealth, initialBufferSeconds, onStop, modifier)
}
