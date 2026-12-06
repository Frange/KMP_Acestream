package com.frange.kmpacestream

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File

@Serializable
data class WindowPrefs(
    val x: Int? = null,
    val y: Int? = null,
    val width: Int = 0,
    val height: Int = 0,
    val maximized: Boolean = false
)

/** Remembers the window size/position between runs and computes sensible defaults. */
object WindowStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val file get() = File(File(System.getProperty("user.home") ?: ".", ".kmpacestream").apply { mkdirs() }, "window.json")

    /** Usable desktop area: excludes the macOS Dock/menu bar and the Windows taskbar. */
    fun workArea(): Rectangle = try {
        GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    } catch (_: Throwable) {
        Rectangle(0, 0, 1440, 860)
    }

    fun load(): WindowPrefs? = try {
        if (file.exists()) json.decodeFromString(WindowPrefs.serializer(), file.readText()).takeIf { it.width > 200 && it.height > 200 } else null
    } catch (_: Exception) {
        null
    }

    fun save(p: WindowPrefs) {
        try {
            file.writeText(json.encodeToString(WindowPrefs.serializer(), p))
        } catch (_: Exception) {
        }
    }

    /** Initial size and position: the saved ones clamped to the work area, or full work-area height by default. */
    fun initial(): Triple<DpSize, WindowPosition, Boolean> {
        val wa = workArea()
        val saved = load()
        val w = (saved?.width ?: minOf(1440, wa.width)).coerceIn(640, wa.width)
        val h = (saved?.height ?: wa.height).coerceIn(480, wa.height)
        val x = (saved?.x ?: (wa.x + (wa.width - w) / 2)).coerceIn(wa.x, wa.x + wa.width - w)
        val y = (saved?.y ?: wa.y).coerceIn(wa.y, wa.y + wa.height - h)
        return Triple(DpSize(w.dp, h.dp), WindowPosition.Absolute(x.dp, y.dp), saved?.maximized == true)
    }
}
