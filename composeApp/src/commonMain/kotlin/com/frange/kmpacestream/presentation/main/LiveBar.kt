package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frange.kmpacestream.shared.domain.model.AceStreamStats

internal val LiveRed = Color(0xFFFF4D4F)
internal val ReplayAmber = Color(0xFFFFB020)

internal fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/**
 * Video-style transport bar for live streams. The thumb sits at the right end while live; dragging it
 * (or using ±10 s) asks the engine for a replay of the retained history, and the pill returns to live.
 */
@Composable
fun LiveBar(
    timeshift: TimeshiftUiState,
    stats: AceStreamStats,
    onSeek: (Long) -> Unit,
    onSkip: (Long) -> Unit,
    onGoLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val canSeek = timeshift.canSeek && !timeshift.busy
    val start = timeshift.startMs.toFloat()
    val end = timeshift.endMs.toFloat().coerceAtLeast(start + 1f)
    val shown = (dragging ?: timeshift.positionMs.toFloat()).coerceIn(start, end)
    val behindMs = (end - shown).toLong()
    val isLiveNow = timeshift.isLive && dragging == null

    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusPill(isLiveNow, behindMs, enabled = !isLiveNow && !timeshift.busy, onClick = onGoLive)

            Slider(
                value = shown,
                onValueChange = { if (canSeek) dragging = it },
                onValueChangeFinished = {
                    dragging?.let { onSeek(it.toLong()) }
                    dragging = null
                },
                valueRange = start..end,
                enabled = canSeek,
                modifier = Modifier.weight(1f).height(28.dp),
                colors = SliderDefaults.colors(
                    thumbColor = if (isLiveNow) LiveRed else ReplayAmber,
                    activeTrackColor = if (isLiveNow) LiveRed else ReplayAmber,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                    disabledThumbColor = LiveRed,
                    disabledActiveTrackColor = LiveRed.copy(alpha = 0.55f),
                    disabledInactiveTrackColor = Color.White.copy(alpha = 0.14f)
                )
            )

            SkipButton("−10 s", canSeek) { onSkip(-10_000) }
            SkipButton("+10 s", canSeek && !timeshift.isLive) { onSkip(10_000) }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val sub = when {
                timeshift.message != null -> timeshift.message
                !timeshift.supported -> "Retroceso no disponible en este stream"
                !timeshift.canSeek -> "Acumulando historial…"
                else -> "Historial disponible: ${formatClock(timeshift.endMs - timeshift.startMs)}"
            }
            Text(sub ?: "", color = if (timeshift.message != null) ReplayAmber else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            Text(
                "↓ ${stats.downloadSpeedKbps} KB/s   ↑ ${stats.uploadSpeedKbps} KB/s   ● ${stats.peersCount} peers",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun StatusPill(live: Boolean, behindMs: Long, enabled: Boolean, onClick: () -> Unit) {
    val color = if (live) LiveRed else ReplayAmber
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .let { if (enabled) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .widthIn(min = 108.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            if (live) "EN DIRECTO" else "−${formatClock(behindMs)}  · IR A DIRECTO",
            color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1
        )
    }
}

@Composable
private fun SkipButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.08f else 0.03f))
            .let { if (enabled) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}
