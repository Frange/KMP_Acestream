package com.frange.zigurat.presentation.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import com.frange.zigurat.shared.domain.model.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SidebarDragTest {
    private val groups0 = listOf("AAA", "BBB", "CCC", "DDD")
    private val library = groups0.flatMapIndexed { gi, g ->
        (1..3).map { StreamItem(id = "%040d".format(gi * 10 + it), name = "$g canal $it", group = g) }
    }

    private fun drag(expanded: Set<String>, from: String, toText: String, dy: Float, expect: List<String>) = runComposeUiTest {
        val order = mutableStateOf(groups0)
        setContent {
            MaterialTheme {
                Sidebar(
                    modifier = Modifier.fillMaxSize(),
                    expanded = expanded,
                    onToggleSection = {},
                    onMoveGroup = { _, _ -> },
                    onDropGroup = { name, idx ->
                        val l = order.value.toMutableList()
                        l.remove(name); l.add(idx.coerceIn(0, l.size), name)
                        order.value = l
                    },
                    onDropChannel = { _, _, _, _ -> },
                    onPinGroup = {},
                    library = library, recents = emptyList(), allGroups = order.value,
                    onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
                    tab = 0, onTab = {}, query = "", onQuery = {},
                    canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
                    pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
                    onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {}
                )
            }
        }
        waitForIdle()
        onNodeWithText(from).performMouseInput {
            moveTo(center)
            press()
            val steps = 20
            repeat(steps) { moveBy(Offset(0f, dy / steps)) }
            release()
        }
        waitForIdle()
        assertEquals(expect, order.value, "dragging $from by $dy with expanded=$expanded")
    }

    @Test fun collapsedMoveDown() = drag(emptySet(), "AAA", "CCC", 120f, listOf("BBB", "CCC", "AAA", "DDD"))
    @Test fun collapsedMoveUp() = drag(emptySet(), "DDD", "BBB", -90f, listOf("AAA", "DDD", "BBB", "CCC"))
    @Test fun expandedMoveUp() = drag(setOf("g:AAA", "g:BBB", "g:CCC", "g:DDD"), "CCC", "AAA", -600f, listOf("CCC", "AAA", "BBB", "DDD"))

    /** Drops [src] on the upper (frac 0.25) or lower (0.75) part of [tgt]'s header, with every group collapsed. */
    private fun dropOn(src: String, tgt: String, frac: Float, expanded: Set<String> = emptySet(), lib: List<StreamItem> = library): List<String> {
        var result = groups0
        runComposeUiTest {
            val order = mutableStateOf(groups0)
            setContent {
                MaterialTheme {
                    Sidebar(
                        modifier = Modifier.fillMaxSize(), expanded = expanded, onToggleSection = {}, onMoveGroup = { _, _ -> },
                        onDropGroup = { name, idx ->
                            val l = order.value.toMutableList()
                            l.remove(name); l.add(idx.coerceIn(0, l.size), name)
                            order.value = l
                        },
                        onDropChannel = { _, _, _, _ -> }, onPinGroup = {},
                        library = lib, recents = emptyList(), allGroups = order.value,
                        onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
                        tab = 0, onTab = {}, query = "", onQuery = {},
                        canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
                        pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
                        onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {}
                    )
                }
            }
            waitForIdle()
            val a = onNodeWithText(src).fetchSemanticsNode().boundsInRoot
            val b = onNodeWithText(tgt).fetchSemanticsNode().boundsInRoot
            val startY = (a.top + a.bottom) / 2
            val endY = b.top + (b.bottom - b.top) * frac + (if (frac > 0.5f) 6f else -6f)
            onNodeWithText(src).performMouseInput {
                moveTo(center)
                press()
                val dy = endY - startY
                repeat(24) { moveBy(Offset(0f, dy / 24)) }
                release()
            }
            waitForIdle()
            result = order.value
        }
        return result
    }

    @Test fun collapsedAllPairs() {
        val problems = mutableListOf<String>()
        for (src in groups0) for (tgt in groups0) {
            if (src == tgt) continue
            for (frac in listOf(0.25f, 0.75f)) {
                val got = dropOn(src, tgt, frac)
                val base = groups0.filter { it != src }.toMutableList()
                val at = base.indexOf(tgt) + if (frac > 0.5f) 1 else 0
                base.add(at, src)
                if (got != base) problems += "$src -> ${if (frac > 0.5f) "after" else "before"} $tgt: expected $base got $got"
            }
        }
        assertEquals(emptyList<String>(), problems)
    }

    /** Long expanded groups: groups fold while one is dragged, so dragging far down still lands cleanly. */
    @Test fun longExpandedGroups() {
        val long = groups0.flatMapIndexed { gi, g -> (1..25).map { StreamItem(id = "%040d".format(gi * 100 + it), name = "$g canal $it", group = g) } }
        val open = groups0.map { "g:$it" }.toSet()
        var result = groups0
        runComposeUiTest {
            val order = mutableStateOf(groups0)
            setContent {
                MaterialTheme {
                    Sidebar(
                        modifier = Modifier.fillMaxSize(), expanded = open, onToggleSection = {}, onMoveGroup = { _, _ -> },
                        onDropGroup = { name, idx ->
                            val l = order.value.toMutableList()
                            l.remove(name); l.add(idx.coerceIn(0, l.size), name)
                            order.value = l
                        },
                        onDropChannel = { _, _, _, _ -> }, onPinGroup = {},
                        library = long, recents = emptyList(), allGroups = order.value,
                        onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
                        tab = 0, onTab = {}, query = "", onQuery = {},
                        canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
                        pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
                        onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {}
                    )
                }
            }
            waitForIdle()
            onNodeWithText("AAA").performMouseInput {
                moveTo(center); press()
                repeat(30) { moveBy(Offset(0f, 8f)) }
                release()
            }
            waitForIdle()
            result = order.value
        }
        assertEquals(listOf("BBB", "CCC", "DDD"), result.filter { it != "AAA" })
        assertEquals("AAA", result.last())
        assert(result.first() != "AAA") { "AAA did not move: $result" }
    }

    /** Several drags in a row inside one composition, letting the UI settle between every mouse move (like a real mouse). */
    @Test fun sequentialDragsWithSettling() {
        var result = groups0
        runComposeUiTest {
            val order = mutableStateOf(groups0)
            setContent {
                MaterialTheme {
                    Sidebar(
                        modifier = Modifier.fillMaxSize(), expanded = emptySet(), onToggleSection = {}, onMoveGroup = { _, _ -> },
                        onDropGroup = { name, idx ->
                            val l = order.value.toMutableList()
                            l.remove(name); l.add(idx.coerceIn(0, l.size), name)
                            order.value = l
                        },
                        onDropChannel = { _, _, _, _ -> }, onPinGroup = {},
                        library = library, recents = emptyList(), allGroups = order.value,
                        onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
                        tab = 0, onTab = {}, query = "", onQuery = {},
                        canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
                        pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
                        onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {}
                    )
                }
            }
            waitForIdle()
            fun step(name: String, dy: Float, expect: List<String>) {
                onNodeWithText(name).performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 4f)) }
                waitForIdle()
                repeat(12) { onNodeWithText(name).performMouseInput { moveBy(Offset(0f, (dy - 4f) / 12)) }; waitForIdle() }
                onNodeWithText(name).performMouseInput { release() }
                waitForIdle()
                assertEquals(expect, order.value, "after dragging $name by $dy")
            }
            step("AAA", 100f, listOf("BBB", "CCC", "AAA", "DDD"))
            step("DDD", -100f, listOf("BBB", "DDD", "CCC", "AAA"))
            step("BBB", 120f, listOf("DDD", "CCC", "BBB", "AAA"))
            step("AAA", -150f, listOf("AAA", "DDD", "CCC", "BBB"))
            result = order.value
        }
    }

    /**
     * Same wiring as the real screen: the group list is derived inside the composable and the drop
     * handler is a local function passed by reference. Several drags in a row must all apply.
     */
    @Test fun sequentialDragsWiredLikeTheScreen() {
        val seen = mutableListOf<List<String>>()
        runComposeUiTest {
            setContent { MaterialTheme { ScreenLikeHost(library, groups0) { seen += it } } }
            waitForIdle()
            fun step(name: String, dy: Float, expect: List<String>) {
                onNodeWithText(name).performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 4f)) }
                waitForIdle()
                repeat(12) { onNodeWithText(name).performMouseInput { moveBy(Offset(0f, (dy - 4f) / 12)) }; waitForIdle() }
                onNodeWithText(name).performMouseInput { release() }
                waitForIdle()
                assertEquals(expect, seen.lastOrNull(), "after dragging $name by $dy")
            }
            step("AAA", 100f, listOf("BBB", "CCC", "AAA", "DDD"))
            step("DDD", -100f, listOf("BBB", "DDD", "CCC", "AAA"))
            step("BBB", 120f, listOf("DDD", "CCC", "BBB", "AAA"))
            step("AAA", -150f, listOf("AAA", "DDD", "CCC", "BBB"))
        }
    }
}

@androidx.compose.runtime.Composable
private fun ScreenLikeHost(library: List<StreamItem>, initial: List<String>, onOrder: (List<String>) -> Unit) {
    var extraGroups by androidx.compose.runtime.remember { mutableStateOf(initial) }
    val allGroups = (extraGroups + library.map { it.group }.filter { it.isNotBlank() })
        .distinctBy { it.lowercase() }
        .filter { g -> library.any { it.group == g } }

    fun moveGroupTo(name: String, index: Int) {
        val l = allGroups.toMutableList()
        if (!l.remove(name)) return
        l.add(index.coerceIn(0, l.size), name)
        extraGroups = l.distinct()
        onOrder(extraGroups)
    }

    Sidebar(
        modifier = Modifier.fillMaxSize(), expanded = emptySet(), onToggleSection = {}, onMoveGroup = { _, _ -> },
        onDropGroup = ::moveGroupTo,
        onDropChannel = { _, _, _, _ -> }, onPinGroup = {},
        library = library, recents = emptyList(), allGroups = allGroups,
        onManageGroups = {}, currentId = null, quickInput = "", onQuickInput = {},
        tab = 0, onTab = {}, query = "", onQuery = {},
        canAddSecond = false, onAddSecond = {}, onPlay = {}, onPlayQuick = {},
        pickingSecond = false, onToggleFavorite = {}, onEdit = {}, onCopy = {},
        onUngroup = {}, onDelete = {}, onImport = {}, onExport = {}, onSettings = {}
    )
}
