package com.frange.zigurat.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.frange.zigurat.presentation.components.AppIcons
import kotlinx.coroutines.launch

/** Lists the TVs found on the network and sends the current channel to the chosen one. */
@Composable
fun CastDialog(
    /** Videos that can be sent (id, name): one, or two while the split view is open. */
    sources: List<RelaySource>,
    bufferSeconds: Int,
    castEnabled: Boolean,
    onEnable: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var targets by remember { mutableStateOf<List<CastClient.Target>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val active = CastClient.active   // targetId -> what it is playing; survives closing the dialog
    val pick = remember { mutableStateMapOf<String, Int>() }
    var busy by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // On the desktop the app re-streams to the TV itself (buffer, mosaic); elsewhere the engine casts directly
    val relay = TvRelay.backend
    val enabled = castEnabled || relay != null

    fun search(refresh: Boolean) {
        if (searching) return
        searching = true
        failed = false
        status = ""
        scope.launch {
            var r = relay?.discover() ?: CastClient.targets(refresh)
            // Right after enabling Cast the engine restarts; keep trying while it refuses connections
            var tries = 0
            while (r.exceptionOrNull() is java.net.ConnectException && tries < 6) {
                kotlinx.coroutines.delay(1500)
                r = relay?.discover() ?: CastClient.targets(refresh)
                tries++
            }
            targets = r.getOrNull()
            if (r.isFailure) {
                failed = true
                status = r.exceptionOrNull()?.message.orEmpty()
            }
            searching = false
        }
    }

    LaunchedEffect(enabled) { if (enabled) search(refresh = true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(18.dp).widthIn(min = 300.dp, max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("cast_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(t("cast_subtitle"), fontSize = 12.sp, color = muted)

                if (!enabled) {
                    Text(t("cast_disabled"), fontSize = 13.sp)
                    Text(t("cast_security"), fontSize = 11.sp, color = muted)
                    Button(onClick = onEnable) { Text(t("cast_enable")) }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (searching) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(t("cast_searching"), fontSize = 12.sp, color = muted)
                        } else {
                            TextButton(onClick = { search(refresh = true) }) { Text(t("cast_search_again")) }
                        }
                    }

                    val list = targets
                    if (!searching && list != null && list.isEmpty() && !failed) {
                        Text(t("cast_none"), fontSize = 13.sp, color = muted)
                    }

                    LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(list.orEmpty(), key = { it.id }) { target ->
                            val playing = active[target.id]
            val mosaicIdx = sources.size   // after the video chips: both videos on one screen
                            val idx = (pick[target.id] ?: 0).coerceIn(0, if (relay != null && sources.size > 1) mosaicIdx else sources.lastIndex)
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(if (playing != null) Color(0xFF3DDC84).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIcons.Cast(if (playing != null) Color(0xFF3DDC84) else muted, 18.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(target.name, fontSize = 13.sp, maxLines = 1)
                                    if (playing != null) Text(t("cast_playing", playing), fontSize = 11.sp, color = Color(0xFF3DDC84), maxLines = 1)
                                }
                                if (playing != null) {
                                    TextButton(enabled = !busy, onClick = {
                                        busy = true
                                        scope.launch {
                                            val r = relay?.stop(target.id) ?: CastClient.stop(target.id)
                                            if (r.isSuccess) { active.remove(target.id); failed = false; status = t("cast_stopped") }
                                            else { failed = true; status = r.exceptionOrNull()?.message.orEmpty() }
                                            busy = false
                                        }
                                    }) { Text(t("cast_stop")) }
                                } else {
                                    Button(enabled = !busy, onClick = {
                                        busy = true
                                        failed = false
                                        status = t("cast_sending")
                                        scope.launch {
                                            val mosaic = relay != null && idx == mosaicIdx
                                            val chosen = if (mosaic) sources else listOf(sources[idx])
                                            val r = if (relay != null) relay.cast(target.id, chosen, mosaic, bufferSeconds) { status = it }
                                                else CastClient.play(target.id, chosen.first().id)
                                            if (r.isSuccess) { active[target.id] = chosen.joinToString(" + ") { it.name }; status = "" }
                                            else { failed = true; status = r.exceptionOrNull()?.message.orEmpty() }
                                            busy = false
                                        }
                                    }) { Text(t("cast_send")) }
                                }
                            }
                            if (playing == null && sources.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sources.indices.forEach { i ->
                                        FilterChip(selected = idx == i, onClick = { pick[target.id] = i }, label = { Text(t("cast_video_n", i + 1), fontSize = 11.sp) })
                                    }
                                    if (relay != null) FilterChip(selected = idx == mosaicIdx, onClick = { pick[target.id] = mosaicIdx }, label = { Text(t("cast_mosaic"), fontSize = 11.sp) })
                            }
                            }
                        }
                    }
                }

                if (enabled && relay == null && sources.size > 1) {
                    val list = targets.orEmpty()
                    Button(
                        enabled = !busy && list.size >= 2,
                        onClick = {
                            busy = true; failed = false; status = t("cast_sending")
                            scope.launch {
                                var err: String? = null
                                for (i in 0..1) {
                                    val r = CastClient.play(list[i].id, sources[i].id)
                                    if (r.isSuccess) active[list[i].id] = sources[i].name else err = r.exceptionOrNull()?.message.orEmpty()
                                }
                                failed = err != null; status = err.orEmpty(); busy = false
                            }
                        }
                    ) { Text(t("cast_both")) }
                    if (list.size < 2) Text(t("cast_both_hint"), fontSize = 11.sp, color = muted)
                }
                if (active.isNotEmpty()) OutlinedButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        active.keys.toList().forEach { id -> if ((relay?.stop(id) ?: CastClient.stop(id)).isSuccess) active.remove(id) }
                        status = t("cast_stopped"); failed = false; busy = false
                    }
                }) { Text(t("cast_stop_all")) }

                if (status.isNotBlank()) Text(
                    status, fontSize = 12.sp,
                    color = if (failed) MaterialTheme.colorScheme.error else muted
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(t("close")) }
                }
            }
        }
    }
}
