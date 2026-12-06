package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
            Text("Ajustes", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Lista compartida en casa", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Guarda tu lista en un servidor de tu red (por ejemplo una Raspberry) y todos tus dispositivos la usarán. " +
                    "Si el servidor no responde, la lista no se actualiza.",
                fontSize = 12.sp, color = muted
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dirección del servidor", fontSize = 12.sp, color = muted)
                CompactField(host, onHost, "192.168.1.7", Modifier.fillMaxWidth())
                Text(
                    LibrarySync.urlFor(host) ?: "Sin dirección: la sincronización está desactivada",
                    fontSize = 11.sp, color = muted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = autoSync, onCheckedChange = onAutoSync)
                Column {
                    Text("Actualizar al abrir la app", fontSize = 13.sp)
                    Text("Solo cambia tu lista si el servidor tiene una versión distinta a la última recibida.", fontSize = 11.sp, color = muted)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, enabled = !busy && LibrarySync.urlFor(host) != null) { Text("Descargar ahora") }
                OutlinedButton(onClick = onUpload, enabled = !busy && LibrarySync.urlFor(host) != null) {
                    Text("Subir mi lista al servidor")
                }
            }
            if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = if (status.startsWith("✕")) MaterialTheme.colorScheme.error else muted)

            HorizontalDivider()
            Text("Acerca de", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("KMP Acestream ${AppInfo.VERSION}", fontSize = 12.sp, color = muted)
        }
    }
}
