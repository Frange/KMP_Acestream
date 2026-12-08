package com.frange.zigurat.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.scale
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
    newVersion: String? = null,
    checking: Boolean = false,
    checkLabel: String = "",
    onCheckLinks: () -> Unit = {},
    onBack: () -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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

        var askPassword by remember { mutableStateOf(false) }
        var password by remember { mutableStateOf("") }
        var passwordBad by remember { mutableStateOf(false) }
        if (askPassword) AlertDialog(
            onDismissRequest = { askPassword = false },
            title = { Text(t("upload_password")) },
            text = {
                Column {
                    OutlinedTextField(
                        password, { password = it; passwordBad = false }, singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        isError = passwordBad
                    )
                    if (passwordBad) Text(t("upload_password_bad"), fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (password == "mkmk") { askPassword = false; password = ""; onUpload() } else passwordBad = true
                }) { Text(t("accept")) }
            },
            dismissButton = { TextButton(onClick = { askPassword = false; password = "" }) { Text(t("cancel")) } }
        )

        @Composable
        fun card(content: @Composable ColumnScope.() -> Unit) = Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content
        )

        @Composable
        fun title(text: String) = Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

        @Composable
        fun chips(content: @Composable RowScope.() -> Unit) =
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)

        @Composable
        fun toggle(label: String, on: Boolean, change: (Boolean) -> Unit) =
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = on, onCheckedChange = change, modifier = Modifier.scale(0.8f))
                Text(label, fontSize = 13.sp)
            }

        val canSync = !busy && LibrarySync.urlFor(host) != null
        val left: @Composable ColumnScope.() -> Unit = {
            card { title(t("settings_language"))
            chips {
                I18n.languages.forEach { (code, label) ->
                    FilterChip(selected = language == code, onClick = { onLanguage(code) }, label = { Text(label) })
                }
            } }
            card { title(t("settings_buffer"))
            chips {
                FilterChip(selected = autoBuffer, onClick = { onBuffer(null, true) }, label = { Text(t("buffer_auto", bufferSeconds)) })
                listOf(3, 6, 10, 15, 20, 30).forEach { sec ->
                    FilterChip(selected = !autoBuffer && bufferSeconds == sec, onClick = { onBuffer(sec, false) }, label = { Text("$sec s") })
                }
            }
            }
            card {
            title(t("settings_cast"))
            toggle(t("settings_cast_toggle"), castEnabled, onCastEnabled)
            if (TvRelay.backend != null) {
                title(t("cast_buffer"))
                chips {
                    listOf(5, 10, 15, 20, 30, 45).forEach { sec ->
                        FilterChip(selected = castBuffer == sec, onClick = { onCastBuffer(sec) }, label = { Text("$sec s") })
                    }
                }
            }
            }
        }
        val right: @Composable ColumnScope.() -> Unit = {
            card { title(t("settings_shared"))
            CompactField(host, onHost, "192.168.1.7", Modifier.fillMaxWidth())
            toggle(t("settings_autosync"), autoSync, onAutoSync)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, enabled = canSync) { Text(t("sync_download")) }
                OutlinedButton(onClick = { password = ""; passwordBad = false; askPassword = true }, enabled = canSync) { Text(t("settings_upload")) }
                OutlinedButton(onClick = onOrganize) { Text(t("organize_btn")) }
            }
            }
            card {
                OutlinedButton(onClick = onCheckLinks) { Text(checkLabel) }
            if (remoteUpdatedAt > 0) Text(t("server_list_date", LibrarySync.formatDate(remoteUpdatedAt)), fontSize = 12.sp, color = muted)
            if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = if (status.startsWith("✕")) MaterialTheme.colorScheme.error else muted)
            }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 720.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (wide) Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), content = left)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), content = right)
                } else {
                    left(); HorizontalDivider(); right()
                }
            }
        }

        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Zigurat Player - v${AppInfo.VERSION} - " + (newVersion?.let { t("version_new", it) } ?: t("version_latest")),
                fontSize = 12.sp, color = if (newVersion != null) MaterialTheme.colorScheme.primary else muted, modifier = Modifier.weight(1f)
            )
            if (showAutoUpdate) toggle(t("update_auto"), autoUpdate, onAutoUpdate)
            OutlinedButton(enabled = !checkingUpdate, onClick = onCheckUpdate) { Text(t("update_check"), fontSize = 12.sp) }
        }
        if (updateStatus.isNotBlank()) Text(updateStatus, fontSize = 12.sp, color = muted, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
    }
}
