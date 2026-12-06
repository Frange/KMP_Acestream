package com.frange.kmpacestream.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frange.kmpacestream.presentation.components.AppIcons
import com.frange.kmpacestream.presentation.components.VideoPlayer
import com.frange.kmpacestream.shared.domain.core.toUiText
import com.frange.kmpacestream.shared.domain.model.StreamItem
import org.koin.compose.viewmodel.koinViewModel

private val Accent = Color(0xFF4C8DFF)
private val Gold = Color(0xFFFFC53D)

private val AppColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1B2F5E),
    onPrimaryContainer = Color(0xFFB6D0FF),
    background = Color(0xFF0E1014),
    onBackground = Color(0xFFECEEF3),
    surface = Color(0xFF161920),
    onSurface = Color(0xFFECEEF3),
    surfaceVariant = Color(0xFF12141A),
    onSurfaceVariant = Color(0xFF8E94A3),
    outline = Color(0xFF2A2E38),
    error = Color(0xFFFF6B7A)
)

private fun getInitialStreamList(): List<StreamItem> {
    val saved = StreamFavoritesManager.loadFavorites()
    return saved.ifEmpty {
        listOf(
            StreamItem("118416583faa3fb4f03800173429b6b844b43a52", "Test funcional nisu", isFavorite = true),
            StreamItem("071b49a1c52d304cae6300e2776022eec7ebe6cd", "Canal de Prueba 2")
        )
    }
}

private val HASH_40 = Regex("(?<![0-9a-fA-F])[0-9a-fA-F]{40}(?![0-9a-fA-F])")

/** Extracts the content id from `acestream://<id>`, `acestream:?content_id=<id>` or a bare id. */
internal fun cleanContentId(rawId: String): String {
    val t = rawId.trim()
    HASH_40.find(t)?.let { return it.value.lowercase() }
    return t.removePrefix("acestream://").removePrefix("ACESTREAM://").substringBefore("?").substringBefore("/").trim()
}

/** Round avatar with the channel initials, colored from its group/name. */
@Composable
fun ChannelAvatar(item: StreamItem, size: Int = 40) {
    val palette = listOf(0xFF4C8DFF, 0xFF8B5CF6, 0xFF14B8A6, 0xFFF97316, 0xFFEC4899, 0xFF22C55E, 0xFFEAB308, 0xFF06B6D4)
    val seed = (item.group.ifBlank { item.name }).hashCode().let { if (it < 0) -it else it }
    val color = Color(palette[seed % palette.size])
    val initials = item.name.split(' ', '+').filter { it.isNotBlank() && it.first().isLetterOrDigit() }
        .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(color.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) { Text(initials, color = color, fontWeight = FontWeight.Bold, fontSize = (size * 0.36f).sp) }
}

@Composable
fun MainScreen(
    viewModel: MainViewModel = koinViewModel(),
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {}
) {
    MaterialTheme(colorScheme = AppColors) {
        val uiState by viewModel.uiState.collectAsState()
        val timeshift by viewModel.timeshift.collectAsState()
        val stats by viewModel.stats.collectAsState()

        var library by remember { mutableStateOf(getInitialStreamList()) }
        var recents by remember { mutableStateOf(StreamFavoritesManager.loadRecents()) }
        var currentId by remember { mutableStateOf("") }
        var quickInput by remember { mutableStateOf("") }
        var tab by remember { mutableIntStateOf(0) }
        var query by remember { mutableStateOf("") }
        var groupFilter by remember { mutableStateOf<String?>(null) }
        var showImport by remember { mutableStateOf(false) }
        var toEdit by remember { mutableStateOf<StreamItem?>(null) }
        var editName by remember { mutableStateOf("") }
        var editId by remember { mutableStateOf("") }
        var editGroup by remember { mutableStateOf("") }
        var extraGroups by remember { mutableStateOf(StreamFavoritesManager.loadGroups()) }
        var showGroups by remember { mutableStateOf(false) }
        val clipboard = LocalClipboardManager.current
        fun copy(text: String) = clipboard.setText(AnnotatedString(text))

        fun saveLibrary(list: List<StreamItem>) {
            library = list.distinctBy { it.id }
            StreamFavoritesManager.saveFavorites(library)
        }

        fun saveRecents(list: List<StreamItem>) {
            recents = list.distinctBy { it.id }.take(30)
            StreamFavoritesManager.saveRecents(recents)
        }

        val allGroups = (extraGroups + library.map { it.group }.filter { it.isNotBlank() })
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

        fun saveExtraGroups(list: List<String>) {
            extraGroups = list.distinct()
            StreamFavoritesManager.saveGroups(extraGroups)
        }

        fun createGroup(name: String) {
            val n = name.trim()
            if (n.isNotBlank() && allGroups.none { it.equals(n, true) }) saveExtraGroups(extraGroups + n)
        }

        fun renameGroup(old: String, new: String) {
            val n = new.trim()
            if (n.isBlank() || n == old) return
            fun ren(l: List<StreamItem>) = l.map { if (it.group == old) it.copy(group = n) else it }
            saveLibrary(ren(library))
            saveRecents(ren(recents))
            saveExtraGroups(extraGroups.map { if (it == old) n else it }.distinct())
            if (groupFilter == old) groupFilter = n
        }

        fun deleteGroup(name: String) {
            fun clear(l: List<StreamItem>) = l.map { if (it.group == name) it.copy(group = "") else it }
            saveLibrary(clear(library))
            saveRecents(clear(recents))
            saveExtraGroups(extraGroups - name)
            if (groupFilter == name) groupFilter = null
        }

        fun assignGroup(id: String, group: String) {
            fun set(l: List<StreamItem>) = l.map { if (it.id == id) it.copy(group = group) else it }
            saveLibrary(set(library))
            saveRecents(set(recents))
        }

        fun play(id: String, name: String? = null) {
            val clean = cleanContentId(id)
            if (clean.isBlank()) return
            currentId = clean
            viewModel.playContent(clean)
            val known = library.find { it.id == clean } ?: recents.find { it.id == clean }
            val item = (known ?: StreamItem(clean, name ?: clean)).let { if (name != null) it.copy(name = name) else it }
            saveRecents(listOf(item) + recents.filter { it.id != clean })
        }

        fun toggleFavorite(item: StreamItem) {
            val now = !(library.find { it.id == item.id }?.isFavorite ?: item.isFavorite)
            val inLib = library.any { it.id == item.id }
            saveLibrary(if (inLib) library.map { if (it.id == item.id) it.copy(isFavorite = now) else it } else library + item.copy(isFavorite = now))
            saveRecents(recents.map { if (it.id == item.id) it.copy(isFavorite = now) else it })
        }

        val launchLink by LaunchLinks.pending.collectAsState()
        LaunchedEffect(launchLink) {
            launchLink?.let {
                quickInput = cleanContentId(it)
                play(it)
                LaunchLinks.pending.value = null
            }
        }

        if (showImport) {
            ImportScreen(
                existingCount = library.size,
                onBack = { showImport = false },
                onImport = { items, replace ->
                    val favs = library.filter { it.isFavorite }.map { it.id }.toSet()
                    val merged = items.map { it.copy(isFavorite = it.id in favs) }
                    saveLibrary(if (replace) merged else (library + merged.filter { n -> library.none { it.id == n.id } }))
                    tab = 0; groupFilter = null; query = ""
                    showImport = false
                }
            )
            return@MaterialTheme
        }

        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (!isFullscreen) {
                Sidebar(
                    library = library,
                    recents = recents,
                    allGroups = allGroups,
                    onManageGroups = { showGroups = true },
                    currentId = currentId.takeIf { uiState is MainUiState.Playing || uiState is MainUiState.Loading },
                    quickInput = quickInput,
                    onQuickInput = { quickInput = it },
                    tab = tab, onTab = { tab = it; groupFilter = null },
                    query = query, onQuery = { query = it },
                    groupFilter = groupFilter, onGroupFilter = { groupFilter = it },
                    onPlay = { play(it.id, it.name); quickInput = "" },
                    onPlayQuick = { play(quickInput) },
                    onToggleFavorite = ::toggleFavorite,
                    onEdit = { toEdit = it; editName = it.name; editId = it.id; editGroup = it.group },
                    onCopy = { copy(it.id) },
                    onDelete = { item ->
                        if (tab == 2) saveRecents(recents.filter { it.id != item.id })
                        else saveLibrary(library.filter { it.id != item.id })
                    },
                    onImport = { showImport = true }
                )
            }

            Column(Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    when (val state = uiState) {
                        is MainUiState.Idle -> EmptyPlayer()
                        is MainUiState.Loading -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(color = Accent)
                            Text("Conectando con el stream…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        is MainUiState.Error -> Text(state.error.toUiText(), color = MaterialTheme.colorScheme.error)
                        is MainUiState.Playing -> key(state.streamUrl) {
                            VideoPlayer(
                                url = state.streamUrl,
                                initialBufferSeconds = 3,
                                onBufferChanged = {},
                                onToggleFullScreen = onToggleFullscreen,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                if (uiState is MainUiState.Playing) {
                    val now = library.find { it.id == currentId } ?: recents.find { it.id == currentId }
                    Row(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(now?.name ?: "Reproduciendo", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        SelectionContainer(Modifier.weight(1f)) {
                            Text(currentId, fontSize = 12.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f))
                                .clickable { copy(currentId) }.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AppIcons.Copy(MaterialTheme.colorScheme.onSurface, 13.dp)
                            Text("Copiar ID", fontSize = 12.sp)
                        }
                    }
                    LiveBar(
                        timeshift = timeshift,
                        stats = stats,
                        onSeek = viewModel::seekTo,
                        onSkip = viewModel::skipBy,
                        onGoLive = viewModel::goLive
                    )
                }
            }
        }

        if (showGroups) {
            GroupsDialog(
                groups = allGroups,
                library = library,
                initialSelected = groupFilter,
                onCreate = ::createGroup,
                onRename = ::renameGroup,
                onDelete = ::deleteGroup,
                onAssign = ::assignGroup,
                onDismiss = { showGroups = false }
            )
        }

        toEdit?.let { target ->
            val newId = cleanContentId(editId).trim().lowercase()
            val idValid = Regex("[0-9a-f]{40}").matches(newId)
            AlertDialog(
                onDismissRequest = { toEdit = null },
                title = { Text("Editar canal") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(editName, { editName = it }, singleLine = true, label = { Text("Nombre") },
                            modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            editId, { editId = it }, singleLine = true, label = { Text("ID (40 caracteres) o acestream://") },
                            isError = !idValid, modifier = Modifier.fillMaxWidth(),
                            supportingText = { if (!idValid) Text("El ID debe tener 40 caracteres hexadecimales") },
                            trailingIcon = {
                                Box(Modifier.clickable { copy(newId.ifEmpty { editId }) }.padding(8.dp)) {
                                    AppIcons.Copy(MaterialTheme.colorScheme.onSurfaceVariant, 16.dp)
                                }
                            }
                        )
                        OutlinedTextField(editGroup, { editGroup = it }, singleLine = true, label = { Text("Grupo (vacío = sin grupo)") },
                            modifier = Modifier.fillMaxWidth())
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GroupChip("Sin grupo", editGroup.isBlank()) { editGroup = "" }
                            allGroups.forEach { g -> GroupChip(g, editGroup == g) { editGroup = g } }
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = idValid, onClick = {
                        fun upd(l: List<StreamItem>) = l.map {
                            if (it.id == target.id) it.copy(id = newId, name = editName.ifBlank { newId }, group = editGroup.trim()) else it
                        }
                        saveLibrary(upd(library))
                        saveRecents(upd(recents))
                        createGroup(editGroup)
                        if (currentId == target.id) currentId = newId
                        toEdit = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { toEdit = null }) { Text("Cancelar") } }
            )
        }
    }
}

@Composable
private fun EmptyPlayer() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(Accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { AppIcons.Play(Accent, 30.dp) }
        Text("Elige un canal para empezar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Selecciona uno de la lista, pega un ID o importa tu lista de canales.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Sidebar(
    library: List<StreamItem>,
    recents: List<StreamItem>,
    allGroups: List<String>,
    onManageGroups: () -> Unit,
    currentId: String?,
    quickInput: String,
    onQuickInput: (String) -> Unit,
    tab: Int, onTab: (Int) -> Unit,
    query: String, onQuery: (String) -> Unit,
    groupFilter: String?, onGroupFilter: (String?) -> Unit,
    onPlay: (StreamItem) -> Unit,
    onPlayQuick: () -> Unit,
    onToggleFavorite: (StreamItem) -> Unit,
    onEdit: (StreamItem) -> Unit,
    onCopy: (StreamItem) -> Unit,
    onDelete: (StreamItem) -> Unit,
    onImport: () -> Unit
) {
    val base = when (tab) {
        0 -> library
        1 -> library.filter { it.isFavorite }
        else -> recents
    }
    val groups = when (tab) {
        0 -> allGroups
        1 -> base.map { it.group }.filter { it.isNotBlank() }.distinct()
        else -> emptyList()
    }
    val shown = base.filter { item ->
        (groupFilter == null || item.group == groupFilter) &&
                (query.isBlank() || item.name.contains(query, true) || item.id.contains(query, true))
    }

    Surface(Modifier.width(340.dp).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ace Player", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${library.size} canales", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Accent).clickable(onClick = onImport)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppIcons.Plus(Color.White, 14.dp)
                    Text("Importar", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Quick open by ID / link
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SidebarField(quickInput, onQuickInput, "ID o acestream://…", Modifier.weight(1f))
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (quickInput.isNotBlank()) Accent else Color.White.copy(alpha = 0.08f))
                        .let { if (quickInput.isNotBlank()) it.clickable(onClick = onPlayQuick) else it },
                    contentAlignment = Alignment.Center
                ) { AppIcons.Play(Color.White, 16.dp) }
            }

            // Tabs
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.05f)).padding(3.dp)
            ) {
                listOf("Canales", "Favoritos", "Recientes").forEachIndexed { i, label ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (tab == i) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onTab(i) }.padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label, fontSize = 12.sp,
                            fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (tab == i) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            SidebarField(query, onQuery, "Buscar canal…", Modifier.fillMaxWidth())

            if (tab != 2) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (groups.isNotEmpty()) item { GroupChip("Todos", groupFilter == null) { onGroupFilter(null) } }
                    items(groups) { g -> GroupChip(g, groupFilter == g) { onGroupFilter(if (groupFilter == g) null else g) } }
                    item { GroupChip("＋ Grupos", false, onClick = onManageGroups) }
                }
            }

            if (shown.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            query.isNotBlank() -> "Sin resultados"
                            tab == 1 -> "Marca canales con la estrella"
                            tab == 2 -> "Aún no has visto nada"
                            else -> "Importa una lista para empezar"
                        },
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(shown, key = { it.id }) { item ->
                        val playing = item.id == currentId
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (playing) Accent.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { onPlay(item) }.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ChannelAvatar(item)
                            Column(Modifier.weight(1f)) {
                                Text(item.name, maxLines = 1, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                                    color = if (playing) Accent else MaterialTheme.colorScheme.onSurface)
                                Text(
                                    item.id,
                                    maxLines = 1, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                if (item.group.isNotBlank()) Text(
                                    item.group, maxLines = 1, fontSize = 10.sp,
                                    color = Accent.copy(alpha = 0.8f)
                                )
                            }
                            IconTap({ onCopy(item) }) { AppIcons.Copy(MaterialTheme.colorScheme.onSurfaceVariant, 14.dp) }
                            IconTap({ onEdit(item) }) { AppIcons.Edit(MaterialTheme.colorScheme.onSurfaceVariant, 14.dp) }
                            IconTap({ onDelete(item) }) { AppIcons.Close(MaterialTheme.colorScheme.onSurfaceVariant, 13.dp) }
                            IconTap({ onToggleFavorite(item) }) {
                                AppIcons.Star(if (item.isFavorite) Gold else MaterialTheme.colorScheme.onSurfaceVariant, item.isFavorite, 18.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTap(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.clip(CircleShape).clickable(onClick = onClick).padding(5.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun GroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, fontSize = 11.sp, maxLines = 1,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Accent else Color.White.copy(alpha = 0.07f))
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 5.dp)
    )
}

@Composable
private fun SidebarField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, modifier = modifier.heightIn(min = 42.dp),
        placeholder = { Text(hint, fontSize = 13.sp) },
        textStyle = TextStyle(fontSize = 13.sp),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Color.Transparent,
            unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
            focusedContainerColor = Color.White.copy(alpha = 0.08f)
        )
    )
}
