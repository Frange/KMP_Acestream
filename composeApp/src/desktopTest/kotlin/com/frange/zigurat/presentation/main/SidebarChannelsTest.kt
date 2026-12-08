package com.frange.zigurat.presentation.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import com.frange.zigurat.shared.domain.model.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SidebarChannelsTest {
    private val h1 = "1".repeat(40); private val h2 = "2".repeat(40); private val h3 = "3".repeat(40)
    private val lib = listOf(
        StreamItem(id = h1, name = "Canal A (Opción 1)", channel = "Canal A", group = "G"),
        StreamItem(id = h2, name = "Canal A (Opción 2)", channel = "Canal A", group = "G", failures = 2),
        StreamItem(id = h3, name = "Canal B", group = "G")
    )

    @Test fun importerReadsChannelAndKeepsTitles() {
        val items = StreamImporter.parse("""{"groups":["G"],"channels":[{"title":"X (Opción 1)","channel":"X","hash":"$h1","group":"G"},{"title":"X (Opción 2)","channel":"X","hash":"$h2","group":"G"}]}""")
        assertEquals(listOf("X", "X"), items.map { it.channelName })
        assertEquals(listOf("X (Opción 1)", "X (Opción 2)"), items.map { it.name })
        val back = StreamImporter.parse(StreamExporter.toJson(items, listOf("G")))
        assertEquals(items.map { it.channel }, back.map { it.channel })
    }

    @Test fun channelsHoldLinksAndSelectionDeletes() = runComposeUiTest {
        var library by mutableStateOf(lib)
        setContent {
            MaterialTheme {
                Sidebar(
                    modifier = Modifier.fillMaxSize(), expanded = setOf("g:G"), onToggleSection = {}, onMoveGroup = { _, _ -> },
                    onDropGroup = { _, _ -> }, onDropChannel = { _, _, _, _ -> }, onPinGroup = {},
                    library = library, recents = emptyList(), allGroups = listOf("G"),
                    onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
                    tab = 0, onTab = {}, query = "", onQuery = {},
                    canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
                    pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
                    onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {},
                    onDeleteMany = { ids -> library = library.filter { it.id !in ids } }
                )
            }
        }
        waitForIdle()
        // two channels, one of them with two links (shown as a single row)
        onNodeWithText("Canal A").assertExists()
        onNodeWithText("Canal B").assertExists()
        onNodeWithText("2 enlaces").assertExists()
        onNodeWithText(h1).assertDoesNotExist()
        // select the channel with two links and delete it
        onNodeWithText("Canal A").performMouseInput { moveTo(center); press() }
        mainClock.advanceTimeBy(800)
        onNodeWithText("Canal A").performMouseInput { release() }
        waitForIdle()
        onNodeWithText("2 seleccionados").assertExists()
        onNodeWithText("Eliminar").performClick()
        waitForIdle()
        onNodeWithText("¿Eliminar 2 enlaces?").assertExists()
        onAllNodesWithText("Eliminar").let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        waitForIdle()
        assertEquals(listOf(h3), library.map { it.id })
    }

    /** Dragging a link of one channel onto another channel moves it there. */
    @Test fun linkDragsToAnotherChannel() = runComposeUiTest {
        var library by mutableStateOf(lib)
        val moves = mutableListOf<String>()
        setContent {
            MaterialTheme {
                Sidebar(
                    modifier = Modifier.fillMaxSize(), expanded = setOf("g:G", "g:G|c:canal a"), onToggleSection = {}, onMoveGroup = { _, _ -> },
                    onDropGroup = { _, _ -> }, onDropChannel = { _, _, _, _ -> }, onPinGroup = {},
                    library = library, recents = emptyList(), allGroups = listOf("G"),
                    onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
                    tab = 0, onTab = {}, query = "", onQuery = {},
                    canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
                    pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
                    onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {},
                    onMoveLink = { id, _, _, ch, _ -> moves += "$id->$ch" }
                )
            }
        }
        waitForIdle()
        val b = onNodeWithText("Canal B").fetchSemanticsNode().boundsInRoot
        onNodeWithText(h2).performMouseInput {
            moveTo(center); press()
            val dy = (b.top + b.bottom) / 2 - center.y
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, dy / 20)) }
            release()
        }
        waitForIdle()
        assertEquals(listOf("$h2->Canal B"), moves)
    }
}
