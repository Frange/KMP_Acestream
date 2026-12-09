package com.frange.zigurat.presentation.components

import com.frange.zigurat.presentation.main.t

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat
import java.nio.ByteBuffer
import javax.swing.SwingUtilities

/**
 * VLC-backed player for desktop. VLC renders into memory (RV32 = BGRA) and each frame is handed to
 * Compose as a Skia bitmap. Needs the `jdk.unsupported` runtime module (vlcj uses sun.misc.Unsafe).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VlcVideoPlayer(
    url: String,
    vlcArgs: List<String>,
    networkCachingMs: Int,
    onToggleFullScreen: () -> Unit,
    onFirstFrame: () -> Unit,
    onProblem: () -> Unit,
    startMuted: Boolean,
    showFullscreen: Boolean = true,
    onHealth: (PlayerHealth) -> Unit = {},
    onStop: (() -> Unit)? = null,
    modifier: Modifier
) {
    val healthCallback by rememberUpdatedState(onHealth)
    val firstFrameCallback by rememberUpdatedState(onFirstFrame)
    val problemCallback by rememberUpdatedState(onProblem)
    var firstFrameSent by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<EmbeddedMediaPlayer?>(null) }
    var playing by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(startMuted) }
    var volume by remember { mutableFloatStateOf(100f) }
    var lastMove by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(url) {
        var factory: MediaPlayerFactory? = null
        var mp: EmbeddedMediaPlayer? = null
        val disposed = java.util.concurrent.atomic.AtomicBoolean(false)
        try {
            factory = MediaPlayerFactory(*vlcArgs.toTypedArray())
            mp = factory.mediaPlayers().newEmbeddedMediaPlayer()

            val format = object : BufferFormatCallback {
                override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat =
                    RV32BufferFormat(sourceWidth, sourceHeight)

                override fun allocatedBuffers(buffers: Array<out ByteBuffer>?) {}
            }
            val render = RenderCallback { _, buffers, fmt ->
                if (buffers.isNullOrEmpty() || fmt == null) return@RenderCallback
                try {
                    val w = fmt.width
                    val h = fmt.height
                    val src = buffers[0]
                    val bytes = ByteArray(w * h * 4)
                    src.rewind()
                    src.get(bytes, 0, bytes.size.coerceAtMost(src.remaining()))
                    val bmp = Bitmap()
                    bmp.installPixels(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.OPAQUE), bytes, w * 4)
                    val image = bmp.asComposeImageBitmap()
                    SwingUtilities.invokeLater {
                        frame = image
                        if (!firstFrameSent) { firstFrameSent = true; firstFrameCallback() }
                    }
                } catch (e: Exception) {
                    SwingUtilities.invokeLater { error = t("vlc_render_error", e.message ?: "") }
                }
            }
            mp.events().addMediaPlayerEventListener(object : uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter() {
                override fun error(mediaPlayer: uk.co.caprica.vlcj.player.base.MediaPlayer?) {
                    if (!disposed.get()) SwingUtilities.invokeLater { problemCallback() }
                }

                private var stalls = 0
                private var stalled = false

                // VLC only reports the cache fill while it is buffering: below 100 % after the first frame is a stall
                override fun buffering(mediaPlayer: uk.co.caprica.vlcj.player.base.MediaPlayer?, newCache: Float) {
                    if (disposed.get() || !firstFrameSent) return
                    val low = newCache < 100f
                    if (low && !stalled) stalls++
                    if (low != stalled) {
                        stalled = low
                        val h = PlayerHealth(-1, stalls, stalled)
                        SwingUtilities.invokeLater { healthCallback(h) }
                    }
                }

                override fun playing(mediaPlayer: uk.co.caprica.vlcj.player.base.MediaPlayer?) {
                    if (startMuted) mediaPlayer?.audio()?.isMute = true
                }

                override fun finished(mediaPlayer: uk.co.caprica.vlcj.player.base.MediaPlayer?) {
                    if (!disposed.get()) SwingUtilities.invokeLater { problemCallback() }
                }
            })
            mp.videoSurface().set(CallbackVideoSurface(format, render, true, null))
            mp.media().play(url, ":network-caching=$networkCachingMs", ":live-caching=$networkCachingMs")
            if (startMuted) mp.audio().isMute = true
            player = mp
        } catch (e: Throwable) {
            error = t("vlc_start_error", e.message ?: "")
        }
        onDispose {
            disposed.set(true)
            player = null
            try {
                mp?.controls()?.stop()
                mp?.release()
                factory?.release()
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val controlsVisible = !playing || now - lastMove < 3000

    Box(
        modifier
            .background(Color.Black)
            .onPointerEvent(PointerEventType.Move) { lastMove = System.currentTimeMillis() }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onToggleFullScreen() }) }
    ) {
        val img = frame
        if (img != null) {
            Image(bitmap = img, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else if (error != null) {
            Text(error!!, color = Color(0xFFFF6B7A), fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))
        }

        if (controlsVisible) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                RoundButton(onClick = {
                    player?.controls()?.setPause(playing)
                    playing = !playing
                }) { if (playing) AppIcons.Pause(Color.White, 18.dp) else AppIcons.Play(Color.White, 18.dp) }

                if (onStop != null) RoundButton(onClick = onStop) { AppIcons.Stop(Color.White, 18.dp) }

                RoundButton(onClick = {
                    muted = !muted
                    player?.audio()?.isMute = muted
                }) { AppIcons.Volume(Color.White, muted || volume == 0f, 18.dp) }

                Slider(
                    value = if (muted) 0f else volume,
                    onValueChange = {
                        volume = it
                        muted = false
                        player?.audio()?.isMute = false
                        player?.audio()?.setVolume(it.toInt())
                    },
                    valueRange = 0f..150f,
                    modifier = Modifier.width(120.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White, activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )

                Text(
                    "${if (muted) 0 else volume.toInt()}%",
                    color = if (volume > 100f && !muted) Color(0xFFFFB020) else Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp, modifier = Modifier.widthIn(min = 38.dp)
                )

                Spacer(Modifier.weight(1f))

                if (showFullscreen) RoundButton(onClick = onToggleFullScreen) { AppIcons.Fullscreen(Color.White, 18.dp) }
            }
        }
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.75f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}
