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
    existingGroups: List<String>,
    onBack: () -> Unit,
    onImport: (items: List<StreamItem>, replace: Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf(false) }
    val parsed = remember(text) { StreamImporter.parse(text) }
    // Per-channel edits made in the preview, kept while the text changes
    val nameEdits = remember { mutableStateMapOf<String, String>() }
    val groupEdits = remember { mutableStateMapOf<String, String>() }
    val items = parsed.map { it.copy(name = nameEdits[it.id] ?: it.name, group = groupEdits[it.id] ?: it.group) }
    val groups = remember(items) { items.map { it.group }.filter { it.isNotBlank() }.distinct() }
    val groupChoices = (existingGroups + parsed.map { it.group }).filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    var bulkGroup by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(8.dp)
            ) { AppIcons.Back(MaterialTheme.colorScheme.onSurface) }
            Column {
                Text(t("import_title"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    t("import_help"),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val pasteArea: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { clipboard.getText()?.text?.let { text = it } }) { Text(t("import_paste")) }
                    TextButton(onClick = { text = "" }, enabled = text.isNotEmpty()) { Text(t("import_clear")) }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    placeholder = { Text(t("import_placeholder")) },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                )
            }

        }
        val preview: @Composable (Modifier) -> Unit = { m ->
            Column(
                m.clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    when {
                        text.isBlank() -> t("import_waiting")
                        items.isEmpty() -> t("import_none")
                        else -> t("import_detected", items.size) + (if (groups.isNotEmpty()) t("import_groups_n", groups.size) else "") + StreamImporter.countDuplicates(text).let { if (it > 0) " · " + t("import_dups", it) else "" }
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (items.isEmpty() && text.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )

                if (items.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactField(bulkGroup, { bulkGroup = it }, t("import_same_group"), Modifier.weight(1f))
                    TextButton(enabled = bulkGroup.isNotBlank(), onClick = {
                        parsed.forEach { groupEdits[it.id] = bulkGroup.trim() }
                    }) { Text(t("import_apply")) }
                }

                LazyColumn(Modifier.weight(1f)) {
                    items(items, key = { it.id }) { item ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChannelAvatar(item, size = 34)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CompactField(item.name, { nameEdits[item.id] = it }, "Nombre", Modifier.fillMaxWidth())
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CompactField(item.group, { groupEdits[item.id] = it }, t("import_group_opt"), Modifier.weight(1f))
                                    var open by remember { mutableStateOf(false) }
                                    if (groupChoices.isNotEmpty()) Box {
                                        Box(
                                            Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.06f))
                                                .clickable { open = true },
                                            contentAlignment = Alignment.Center
                                        ) { AppIcons.Chevron(MaterialTheme.colorScheme.onSurfaceVariant, true, 12.dp) }
                                        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                            DropdownMenuItem(text = { Text(t("no_group")) }, onClick = { open = false; groupEdits[item.id] = "" })
                                            groupChoices.forEach { g ->
                                                DropdownMenuItem(text = { Text(g) }, onClick = { open = false; groupEdits[item.id] = g })
                                            }
                                        }
                                    }
                                }
                                Text(
                                    item.id.take(10) + "…", fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                )
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !replace, onClick = { replace = false }, label = { Text(t("import_add")) })
                    FilterChip(
                        selected = replace, onClick = { replace = true },
                        label = { Text(t("import_replace", existingCount)) }
                    )
                }
                Button(
                    onClick = { onImport(items, replace) },
                    enabled = items.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(t("import_do", items.size)) }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (maxWidth < 700.dp) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pasteArea(Modifier.fillMaxWidth().weight(0.4f))
                    preview(Modifier.fillMaxWidth().weight(0.6f))
                }
            } else {
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    pasteArea(Modifier.weight(1f).fillMaxHeight())
                    preview(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}
