package com.frange.kmpacestream

import com.frange.kmpacestream.presentation.main.LaunchLinks
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileLock
import kotlin.concurrent.thread

/**
 * Keeps a single app instance. Who is the primary instance is decided by an OS file lock (released
 * automatically when the process dies), not by a network port, so a blocked or reserved port can never
 * lead to several copies running at once. A second launch (e.g. Windows opening an acestream:// link while
 * the app is already running) forwards its link over a loopback socket to the first one and exits.
 */
object SingleInstance {
    private val PORTS = listOf(47879, 47880, 47881, 47882, 47883)
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val dir get() = File(System.getProperty("user.home") ?: ".", ".kmpacestream").apply { mkdirs() }
    private val portFile get() = File(dir, "app.port")

    // Held for the whole life of the process
    private var lockFile: RandomAccessFile? = null
    private var lock: FileLock? = null

    /** Incremented whenever another launch asks the window to come to the front. */
    val focusRequests = MutableStateFlow(0)

    /** Returns true when this process is the primary instance. */
    fun becomePrimary(): Boolean {
        try {
            val raf = RandomAccessFile(File(dir, "app.lock"), "rw")
            val l = try { raf.channel.tryLock() } catch (_: java.nio.channels.OverlappingFileLockException) { null }
            if (l == null) { raf.close(); return false }
            lockFile = raf
            lock = l
        } catch (_: Exception) {
            // The lock could not be used at all (read-only home?): behave as the only instance
        }
        startListener()
        return true
    }

    private fun startListener() {
        val server = PORTS.firstNotNullOfOrNull { p ->
            try { ServerSocket(p, 8, loopback) } catch (_: Exception) { null }
        } ?: return
        try { portFile.writeText(server.localPort.toString()) } catch (_: Exception) {}
        thread(isDaemon = true, name = "single-instance") {
            while (true) {
                try {
                    server.accept().use { s ->
                        s.soTimeout = 2000
                        val line = s.getInputStream().bufferedReader().readLine().orEmpty().trim()
                        if (line.startsWith("acestream:", ignoreCase = true)) LaunchLinks.pending.value = line
                        focusRequests.value++
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    /** Sends the link (or an empty line to just focus) to the running instance. */
    fun forwardToPrimary(link: String?): Boolean {
        val saved = try { portFile.readText().trim().toIntOrNull() } catch (_: Exception) { null }
        val ports = listOfNotNull(saved) + PORTS.filter { it != saved }
        repeat(3) {
            for (p in ports) {
                try {
                    Socket(loopback, p).use { it.getOutputStream().apply { write(((link ?: "") + "\n").toByteArray()); flush() } }
                    return true
                } catch (_: Exception) {
                }
            }
            Thread.sleep(700)
        }
        return false
    }
}
