package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.frange.kmpacestream.presentation.components.AppIcons
import com.frange.kmpacestream.shared.domain.model.StreamItem

/**
 * Group manager: create / rename / delete groups and add or remove channels from the selected group.
 * Deleting a group never deletes channels; they just become ungrouped.
 */
@Composable
fun GroupsDialog(
    groups: List<String>,
    library: List<StreamItem>,
    initialSelected: String?,
    onCreate: (String) -> Unit,
    onRename: (old: String, new: String) -> Unit,
    onDelete: (String) -> Unit,
    onAssign: (id: String, group: String) -> Unit,
    onMove: (name: String, delta: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(initialSelected?.takeIf { it in groups }) }
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var addQuery by remember { mutableStateOf("") }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    // Keep selection valid after rename/delete
    if (selected != null && selected !in groups) selected = null

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.widthIn(max = 1100.dp).fillMaxWidth(0.84f).heightIn(max = 760.dp).fillMaxHeight(0.88f)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Grupos", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Organiza tus canales. Al borrar un grupo, sus canales se conservan sin grupo.", fontSize = 12.sp, color = muted)
                    }
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }

                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    // ---- Left: groups
                    Column(Modifier.weight(0.8f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val canCreate = newName.isNotBlank() && groups.none { it.equals(newName.trim(), true) }
                            val create = { if (canCreate) { onCreate(newName.trim()); selected = newName.trim(); newName = "" } }
                            CompactField(newName, { newName = it }, "Nuevo grupo…", Modifier.weight(1f), onSubmit = create)
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (canCreate) Color(0xFF4C8DFF) else Color.White.copy(alpha = 0.08f))
                                    .let { if (canCreate) it.clickable { create() } else it },
                                contentAlignment = Alignment.Center
                            ) { AppIcons.Plus(Color.White, 14.dp) }
                        }
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(groups, key = { it }) { g ->
                                val count = library.count { it.group == g }
                                if (renaming == g) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CompactField(renameText, { renameText = it }, "Nombre", Modifier.weight(1f))
                                        TextButton(enabled = renameText.isNotBlank(), onClick = {
                                            val n = renameText.trim()
                                            onRename(g, n)
                                            if (selected == g) selected = n
                                            renaming = null
                                        }) { Text("Guardar") }
                                    }
                                } else {
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                            .background(if (selected == g) Color(0xFF4C8DFF).copy(alpha = 0.18f) else Color.Transparent)
                                            .clickable { selected = g }.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(g, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                            Text("$count canales", fontSize = 11.sp, color = muted)
                                        }
                                        val idx = groups.indexOf(g)
                                        if (idx > 0) SmallIconButton({ onMove(g, -1) }) { AppIcons.ChevronUp(muted, 14.dp) }
                                        else Spacer(Modifier.size(28.dp))
                                        if (idx < groups.lastIndex) SmallIconButton({ onMove(g, 1) }) { AppIcons.Chevron(muted, true, 14.dp) }
                                        else Spacer(Modifier.size(28.dp))
                                        SmallIconButton({ renaming = g; renameText = g }) { AppIcons.Edit(muted, 14.dp) }
                                        SmallIconButton({ onDelete(g) }) { AppIcons.Close(muted, 13.dp) }
                                    }
                                }
                            }
                            if (groups.isEmpty()) item {
                                Text("Aún no hay grupos. Crea el primero arriba.", fontSize = 12.sp, color = muted, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }

                    // ---- Right: members of the selected group
                    Column(
                        Modifier.weight(1.4f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.04f)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val g = selected
                        if (g == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Selecciona un grupo para gestionar sus canales", fontSize = 13.sp, color = muted)
                            }
                        } else {
                            val members = library.filter { it.group == g }
                            val candidates = library.filter { it.group != g }.filter {
                                addQuery.isBlank() || it.name.contains(addQuery, true) || it.id.contains(addQuery, true)
                            }
                            Text("En «$g» (${members.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            LazyColumn(Modifier.weight(1f)) {
                                items(members, key = { "m" + it.id }) { m ->
                                    MemberRow(m, subtitle = m.id, actionLabel = "Quitar", onAction = { onAssign(m.id, "") })
                                }
                                if (members.isEmpty()) item { Text("Vacío. Añade canales abajo.", fontSize = 12.sp, color = muted, modifier = Modifier.padding(6.dp)) }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Text("Añadir canales", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            CompactField(addQuery, { addQuery = it }, "Buscar para añadir…", Modifier.fillMaxWidth())
                            LazyColumn(Modifier.weight(1f)) {
                                items(candidates, key = { "c" + it.id }) { c ->
                                    MemberRow(
                                        c, subtitle = if (c.group.isBlank()) c.id else "Ahora en «${c.group}»",
                                        actionLabel = "Añadir", onAction = { onAssign(c.id, g) }
                                    )
                                }
                                if (candidates.isEmpty()) item { Text("No hay más canales.", fontSize = 12.sp, color = muted, modifier = Modifier.padding(6.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberRow(item: StreamItem, subtitle: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChannelAvatar(item, size = 30)
        Column(Modifier.weight(1f)) {
            Text(item.name, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 10.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            actionLabel, fontSize = 12.sp, color = Color(0xFF4C8DFF), fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SmallIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.clip(CircleShape).clickable(onClick = onClick).padding(7.dp), contentAlignment = Alignment.Center) { content() }
}
