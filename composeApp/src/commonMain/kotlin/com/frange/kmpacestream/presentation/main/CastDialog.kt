package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.frange.kmpacestream.presentation.components.AppIcons
import kotlinx.coroutines.launch

/** Lists the TVs found on the network and sends the current channel to the chosen one. */
@Composable
fun CastDialog(
    contentId: String,
    channelName: String,
    castEnabled: Boolean,
    onEnable: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var targets by remember { mutableStateOf<List<CastClient.Target>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    var castingTo by remember { mutableStateOf<CastClient.Target?>(null) }
    var busy by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    fun search(refresh: Boolean) {
        if (searching) return
        searching = true
        failed = false
        status = ""
        scope.launch {
            var r = CastClient.targets(refresh)
            // Right after enabling Cast the engine restarts; keep trying while it refuses connections
            var tries = 0
            while (r.exceptionOrNull() is java.net.ConnectException && tries < 6) {
                kotlinx.coroutines.delay(1500)
                r = CastClient.targets(refresh)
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

    LaunchedEffect(castEnabled) { if (castEnabled) search(refresh = true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(18.dp).widthIn(min = 300.dp, max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("cast_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(t("cast_subtitle", channelName), fontSize = 12.sp, color = muted)

                if (!castEnabled) {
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
                            val active = castingTo?.id == target.id
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(if (active) Color(0xFF3DDC84).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIcons.Cast(if (active) Color(0xFF3DDC84) else muted, 18.dp)
                                Text(target.name, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                if (active) {
                                    TextButton(enabled = !busy, onClick = {
                                        busy = true
                                        scope.launch {
                                            val r = CastClient.stop(target.id)
                                            if (r.isSuccess) { castingTo = null; failed = false; status = t("cast_stopped") }
                                            else { failed = true; status = r.exceptionOrNull()?.message.orEmpty() }
                                            busy = false
                                        }
                                    }) { Text(t("cast_stop")) }
                                } else {
                                    Button(enabled = !busy, onClick = {
                                        busy = true
                                        failed = false
                                        status = t("cast_sending", target.name)
                                        scope.launch {
                                            val r = CastClient.play(target.id, contentId)
                                            if (r.isSuccess) { castingTo = target; status = t("cast_playing", target.name) }
                                            else { failed = true; status = r.exceptionOrNull()?.message.orEmpty() }
                                            busy = false
                                        }
                                    }) { Text(t("cast_send")) }
                                }
                            }
                        }
                    }
                }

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
