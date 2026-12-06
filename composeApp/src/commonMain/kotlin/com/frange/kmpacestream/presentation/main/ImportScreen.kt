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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frange.kmpacestream.presentation.components.AppIcons
import com.frange.kmpacestream.shared.domain.model.StreamItem

@Composable
fun ImportScreen(
    existingCount: Int,
    onBack: () -> Unit,
    onImport: (items: List<StreamItem>, replace: Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf(false) }
    val items = remember(text) { StreamImporter.parse(text) }
    val groups = remember(items) { items.map { it.group }.filter { it.isNotBlank() }.distinct() }
    val clipboard = LocalClipboardManager.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(8.dp)
            ) { AppIcons.Back(MaterialTheme.colorScheme.onSurface) }
            Column {
                Text("Importar canales", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Pega un JSON, una lista M3U o enlaces acestream:// y detectaremos los canales.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(Modifier.weight(1f).fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Left: paste area
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { clipboard.getText()?.text?.let { text = it } }) { Text("Pegar del portapapeles") }
                    TextButton(onClick = { text = "" }, enabled = text.isNotEmpty()) { Text("Limpiar") }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text("Pega aquí el texto…") },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                )
            }

            // Right: detection preview
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    when {
                        text.isBlank() -> "Esperando texto…"
                        items.isEmpty() -> "No se ha detectado ningún enlace"
                        else -> "${items.size} canales detectados" + if (groups.isNotEmpty()) " · ${groups.size} grupos" else ""
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (items.isEmpty() && text.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )

                LazyColumn(Modifier.weight(1f)) {
                    items(items, key = { it.id }) { item ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChannelAvatar(item, size = 34)
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium)
                                Text(
                                    listOf(item.group, item.id.take(10) + "…").filter { it.isNotBlank() }.joinToString(" · "),
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                )
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !replace, onClick = { replace = false }, label = { Text("Añadir a mi lista") })
                    FilterChip(
                        selected = replace, onClick = { replace = true },
                        label = { Text("Reemplazar ($existingCount)") }
                    )
                }
                Button(
                    onClick = { onImport(items, replace) },
                    enabled = items.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Importar ${items.size} canales") }
            }
        }
    }
}
