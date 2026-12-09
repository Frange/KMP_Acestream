package com.frange.zigurat.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sun.jna.Platform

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
    val args = buildList {
        add("--no-video-title-show")
        add("--no-osd")
        // Windows has had decoding/render problems with hardware acceleration; keep it off there.
        if (Platform.isWindows()) add("--avcodec-hw=none") else add("--avcodec-hw=any")
    }
    VlcVideoPlayer(
        // web streams go through the local pass-through (VLC cannot read compressed playlists)
        url = HlsProxy.wrap(url),
        vlcArgs = args,
        networkCachingMs = initialBufferSeconds.coerceAtLeast(1) * 1000,
        onToggleFullScreen = onToggleFullScreen,
        onFirstFrame = onFirstFrame,
        onProblem = onProblem,
        startMuted = startMuted,
        showFullscreen = showFullscreen,
        onHealth = onHealth,
        onStop = onStop,
        modifier = modifier
    )
}
