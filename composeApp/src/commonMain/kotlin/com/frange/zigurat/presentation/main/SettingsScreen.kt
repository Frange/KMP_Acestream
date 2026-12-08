package com.frange.zigurat.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frange.zigurat.presentation.components.AppIcons

@Composable
fun SettingsScreen(
    host: String,
    onHost: (String) -> Unit,
    autoSync: Boolean,
    onAutoSync: (Boolean) -> Unit,
    status: String,
    busy: Boolean,
    remoteUpdatedAt: Long,
    castEnabled: Boolean,
    onCastEnabled: (Boolean) -> Unit,
    language: String,
    bufferSeconds: Int,
    autoBuffer: Boolean,
    onBuffer: (Int?, Boolean) -> Unit,
    updateStatus: String,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    onLanguage: (String) -> Unit,
    castBuffer: Int = 15,
    autoUpdate: Boolean = true,
    onAutoUpdate: (Boolean) -> Unit = {},
    showAutoUpdate: Boolean = false,
    onCastBuffer: (Int) -> Unit = {},
    onDownload: () -> Unit,
    onUpload: () -> Unit,
    onOrganize: () -> Unit = {},
    onBack: () -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(8.dp)) {
                AppIcons.Back(MaterialTheme.colorScheme.onSurface)
            }
            Text(t("settings"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(t("settings_language"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                I18n.languages.forEach { (code, label) ->
                    FilterChip(selected = language == code, onClick = { onLanguage(code) }, label = { Text(label) })
                }
            }

            HorizontalDivider()
            Text(t("settings_buffer"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(t("settings_buffer_help"), fontSize = 11.sp, color = muted)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = autoBuffer, onClick = { onBuffer(null, true) }, label = { Text(t("buffer_auto", bufferSeconds)) })
                listOf(3, 6, 10, 15, 20, 30).forEach { s ->
                    FilterChip(selected = !autoBuffer && bufferSeconds == s, onClick = { onBuffer(s, false) }, label = { Text("$s s") })
                }
            }

            if (TvRelay.backend != null) {
                HorizontalDivider()
                Text(t("cast_buffer"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(t("cast_buffer_help"), fontSize = 11.sp, color = muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 20, 30, 45).forEach { s ->
                        FilterChip(selected = castBuffer == s, onClick = { onCastBuffer(s) }, label = { Text("$s s") })
                    }
                }
            }

            HorizontalDivider()
            Text(t("settings_cast"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = castEnabled, onCheckedChange = onCastEnabled)
                Column {
                    Text(t("settings_cast_toggle"), fontSize = 13.sp)
                    Text(t("settings_cast_help"), fontSize = 11.sp, color = muted)
                }
            }

            HorizontalDivider()
            Text(t("settings_shared"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                t("settings_shared_help"),
                fontSize = 12.sp, color = muted
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(t("settings_server"), fontSize = 12.sp, color = muted)
                CompactField(host, onHost, "192.168.1.7", Modifier.fillMaxWidth())
                Text(
                    LibrarySync.urlFor(host) ?: t("settings_no_address"),
                    fontSize = 11.sp, color = muted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = autoSync, onCheckedChange = onAutoSync)
                Column {
                    Text(t("settings_autosync"), fontSize = 13.sp)
                    Text(t("settings_autosync_help"), fontSize = 11.sp, color = muted)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, enabled = !busy && LibrarySync.urlFor(host) != null) { Text("Descargar ahora") }
                OutlinedButton(onClick = onUpload, enabled = !busy && LibrarySync.urlFor(host) != null) {
                    Text(t("settings_upload"))
                }
            }
            OutlinedButton(onClick = onOrganize) { Text(t("organize_btn")) }
            if (remoteUpdatedAt > 0) Text(t("server_list_date", LibrarySync.formatDate(remoteUpdatedAt)), fontSize = 12.sp, color = muted)
            if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = if (status.startsWith("✕")) MaterialTheme.colorScheme.error else muted)

            HorizontalDivider()
            Text(t("settings_about"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (showAutoUpdate) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = autoUpdate, onCheckedChange = onAutoUpdate)
                Column {
                    Text(t("update_auto"), fontSize = 13.sp)
                    Text(t("update_auto_help"), fontSize = 11.sp, color = muted)
                }
            }
            OutlinedButton(enabled = !checkingUpdate, onClick = onCheckUpdate) { Text(t("update_check")) }
            if (updateStatus.isNotBlank()) Text(updateStatus, fontSize = 12.sp, color = muted)
            Text("Zigurat Player ${AppInfo.VERSION}", fontSize = 12.sp, color = muted)
        }
    }
}
