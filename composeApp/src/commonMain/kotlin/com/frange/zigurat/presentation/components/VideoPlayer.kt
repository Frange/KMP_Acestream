package com.frange.zigurat.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun VideoPlayer(
    url: String,
    initialBufferSeconds: Int = 3,
    onBufferChanged: (Int) -> Unit = {},
    onToggleFullScreen: () -> Unit = {},
    onFirstFrame: () -> Unit = {},
    /** The stream ended or errored; the caller decides whether to reconnect. */
    onProblem: () -> Unit = {},
    startMuted: Boolean = false,
    /** Show the full-screen button in the control bar (only one pane needs it in the split view). */
    showFullscreen: Boolean = true,
    onHealth: (PlayerHealth) -> Unit = {},
    /** Shows a stop button next to pause: ends the playback and returns to the empty player. */
    onStop: (() -> Unit)? = null,
    modifier: Modifier = Modifier
)