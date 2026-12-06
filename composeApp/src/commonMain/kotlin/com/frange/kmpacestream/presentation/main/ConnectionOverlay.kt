package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frange.kmpacestream.shared.domain.model.AceStreamStats

private val Ok = Color(0xFF3DDC84)
private val Warn = Color(0xFFFFB020)

private fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)

/**
 * Progress panel shown over the player until the first video frame appears.
 * Reports which stage the connection is in, so a stalled stream can be told apart from a slow one.
 *
 * @param engineUp the local engine answered its health check.
 * @param resolving the engine is still looking the stream up (no playback URL yet).
 */
@Composable
fun ConnectionOverlay(
    engineUp: Boolean,
    resolving: Boolean,
    elapsedSec: Int,
    stats: AceStreamStats,
    reconnect: Int = 0,
    modifier: Modifier = Modifier
) {
    val hasPeers = stats.peersCount > 0
    val hasData = stats.downloadedBytes > 0 || stats.downloadSpeedKbps > 0

    data class Step(val label: String, val done: Boolean, val detail: String = "")
    val engineReady = engineUp && !resolving
    val steps = listOf(
        Step("Motor", engineUp, if (engineUp) "activo" else "no responde, reiniciando…"),
        Step("Canal", engineUp && !resolving, if (!engineUp) "" else if (resolving) "localizando en la red…" else "encontrado"),
        Step("Fuentes", hasPeers, if (hasPeers) "${stats.peersCount} peers" else if (engineReady) "buscando…" else ""),
        Step(
            "Datos", hasData,
            if (hasData) "${stats.downloadSpeedKbps} KB/s · ${mb(stats.downloadedBytes)}" else if (hasPeers) "esperando…" else ""
        ),
        Step("Vídeo", false, if (hasData) "llenando buffer…" else "")
    )
    val current = steps.indexOfFirst { !it.done }

    val warning = when {
        !engineUp && elapsedSec >= 8 -> "El motor no responde. Se está intentando reiniciar."
        resolving && engineUp && elapsedSec >= 20 -> "El motor tarda más de lo normal en localizar el canal."
        engineReady && !hasPeers && elapsedSec >= 45 ->
            "Sin peers tras ${elapsedSec}s. Es probable que el canal esté caído o no tenga emisores."
        engineReady && !hasPeers && elapsedSec >= 20 ->
            "Aún sin peers (${elapsedSec}s). Puede que el canal esté inactivo."
        hasPeers && !hasData && elapsedSec >= 25 ->
            "Hay peers pero no llegan datos. Puede que el canal esté caído."
        hasData && elapsedSec >= 40 -> "Recibiendo datos, pero el vídeo aún no arranca."
        else -> null
    }

    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp, modifier = Modifier.size(30.dp))
        Text(if (reconnect > 0) "Reconectando ($reconnect/3)… ${elapsedSec}s" else "Conectando… ${elapsedSec}s", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)

        Column(
            Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            steps.forEachIndexed { i, step ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(9.dp).clip(CircleShape).background(
                            when {
                                step.done -> Ok
                                i == current -> Warn
                                else -> Color.White.copy(alpha = 0.2f)
                            }
                        )
                    )
                    Text(step.label, fontSize = 12.sp, color = Color.White.copy(alpha = if (step.done || i == current) 0.95f else 0.45f),
                        modifier = Modifier.width(60.dp))
                    Text(step.detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (warning != null) {
            Text(
                warning, fontSize = 12.sp, color = Warn,
                modifier = Modifier.widthIn(max = 360.dp)
            )
        }
    }
}
