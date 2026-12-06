package com.frange.kmpacestream

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.win32.StdCallLibrary
import java.awt.Window

/**
 * Real full screen on Windows: removes the title bar and borders of the window and stretches it over the
 * whole monitor (taskbar included), like any video player. Java's own full-screen mode leaves the taskbar
 * and margins on some Windows setups.
 */
object WindowsFullscreen {
    private const val GWL_STYLE = -16
    private const val WS_CAPTION = 0x00C00000L
    private const val WS_THICKFRAME = 0x00040000L
    private const val WS_MAXIMIZE = 0x01000000L
    private const val SWP_NOZORDER = 0x0004
    private const val SWP_FRAMECHANGED = 0x0020
    private const val SWP_SHOWWINDOW = 0x0040
    private const val SW_MAXIMIZE = 3
    private const val MONITOR_DEFAULTTONEAREST = 2

    @Structure.FieldOrder("left", "top", "right", "bottom")
    class Rect : Structure() {
        @JvmField var left = 0
        @JvmField var top = 0
        @JvmField var right = 0
        @JvmField var bottom = 0
    }

    @Structure.FieldOrder("cbSize", "monitor", "work", "flags")
    class MonitorInfo : Structure() {
        @JvmField var cbSize = 40
        @JvmField var monitor = Rect()
        @JvmField var work = Rect()
        @JvmField var flags = 0
    }

    @Suppress("FunctionName")
    private interface User32 : StdCallLibrary {
        fun GetWindowLongW(hwnd: Pointer, index: Int): Int
        fun SetWindowLongW(hwnd: Pointer, index: Int, value: Int): Int
        fun GetWindowRect(hwnd: Pointer, rect: Rect): Boolean
        fun SetWindowPos(hwnd: Pointer, after: Pointer?, x: Int, y: Int, w: Int, h: Int, flags: Int): Boolean
        fun MonitorFromWindow(hwnd: Pointer, flags: Int): Pointer?
        fun GetMonitorInfoW(monitor: Pointer, info: MonitorInfo): Boolean
        fun ShowWindow(hwnd: Pointer, cmd: Int): Boolean
    }

    private val user32: User32? by lazy {
        runCatching { Native.load("user32", User32::class.java) }.getOrNull()
    }

    private var savedStyle = 0
    private var savedRect = Rect()
    private var wasMaximized = false

    private fun hwnd(window: Window): Pointer? =
        runCatching { Native.getComponentPointer(window) }.getOrNull()

    /** Returns false when it could not be applied (the caller then falls back to the normal behaviour). */
    fun set(window: Window, on: Boolean): Boolean {
        val u = user32 ?: return false
        val h = hwnd(window) ?: return false
        return runCatching {
            if (on) {
                val style = u.GetWindowLongW(h, GWL_STYLE)
                savedStyle = style
                wasMaximized = style.toLong() and WS_MAXIMIZE != 0L
                u.GetWindowRect(h, savedRect)
                val mi = MonitorInfo()
                val mon = u.MonitorFromWindow(h, MONITOR_DEFAULTTONEAREST) ?: return false
                if (!u.GetMonitorInfoW(mon, mi)) return false
                val bare = (style.toLong() and (WS_CAPTION or WS_THICKFRAME).inv()).toInt()
                u.SetWindowLongW(h, GWL_STYLE, bare)
                val r = mi.monitor
                u.SetWindowPos(h, Pointer.createConstant(-1), r.left, r.top, r.right - r.left, r.bottom - r.top, SWP_FRAMECHANGED or SWP_SHOWWINDOW)
            } else {
                u.SetWindowLongW(h, GWL_STYLE, savedStyle)
                val r = savedRect
                u.SetWindowPos(h, Pointer.createConstant(-2), r.left, r.top, r.right - r.left, r.bottom - r.top, SWP_FRAMECHANGED or SWP_SHOWWINDOW)
                if (wasMaximized) u.ShowWindow(h, SW_MAXIMIZE)
            }
            true
        }.getOrDefault(false)
    }
}
