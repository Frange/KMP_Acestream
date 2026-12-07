package com.frange.kmpacestream.presentation.main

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
import com.frange.kmpacestream.presentation.components.AppIcons

@Composable
fun SettingsScreen(
    host: String,
    onHost: (String) -> Unit,
    autoSync: Boolean,
    onAutoSync: (Boolean) -> Unit,
    status: String,
    busy: Boolean,
    castEnabled: Boolean,
    onCastEnabled: (Boolean) -> Unit,
    language: String,
    bufferSeconds: Int,
    autoBuffer: Boolean,
    onBuffer: (Int?, Boolean) -> Unit,
    updateStatus: String,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    warp: Boolean?,
    warnNoWarp: Boolean,
    onWarnNoWarp: (Boolean) -> Unit,
    onOpenWarp: () -> Unit,
    onLanguage: (String) -> Unit,
    onDownload: () -> Unit,
    onUpload: () -> Unit,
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

            HorizontalDivider()
            Text(t("settings_warp"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(t("settings_warp_help"), fontSize = 11.sp, color = muted)
            Text(
                when (warp) { true -> t("warp_status_on"); false -> t("warp_status_off"); null -> t("warp_status_unknown") },
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = warnNoWarp, onCheckedChange = onWarnNoWarp)
                Text(t("warp_warn"), fontSize = 13.sp)
            }
            OutlinedButton(onClick = onOpenWarp) { Text(t("warp_open")) }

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
            if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = if (status.startsWith("✕")) MaterialTheme.colorScheme.error else muted)

            HorizontalDivider()
            Text(t("settings_about"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            OutlinedButton(enabled = !checkingUpdate, onClick = onCheckUpdate) { Text(t("update_check")) }
            if (updateStatus.isNotBlank()) Text(updateStatus, fontSize = 12.sp, color = muted)
            Text("KMP Acestream ${AppInfo.VERSION}", fontSize = 12.sp, color = muted)
        }
    }
}
