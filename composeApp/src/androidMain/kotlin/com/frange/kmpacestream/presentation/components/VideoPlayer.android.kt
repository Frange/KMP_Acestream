package com.frange.kmpacestream.presentation.components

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
    modifier: Modifier
) {
    AndroidVideoPlayer(url, onToggleFullScreen, onFirstFrame, onProblem, startMuted, modifier)
}
