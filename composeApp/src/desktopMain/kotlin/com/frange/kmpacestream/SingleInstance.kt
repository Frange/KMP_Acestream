package com.frange.kmpacestream

import com.frange.kmpacestream.presentation.main.LaunchLinks
import kotlinx.coroutines.flow.MutableStateFlow
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Keeps a single app window. A second launch (e.g. Windows opening an acestream:// link while the app
 * is already running) forwards its link over a loopback socket to the first instance and exits.
 */
object SingleInstance {
    private const val PORT = 47879
    private val loopback = InetAddress.getByName("127.0.0.1")

    /** Incremented whenever another launch asks the window to come to the front. */
    val focusRequests = MutableStateFlow(0)

    /** Returns true when this process is the primary instance and now listens for forwarded links. */
    fun becomePrimary(): Boolean {
        val server = try {
            ServerSocket(PORT, 8, loopback)
        } catch (_: Exception) {
            return false
        }
        thread(isDaemon = true, name = "single-instance") {
            while (true) {
                try {
                    server.accept().use { s ->
                        val line = s.getInputStream().bufferedReader().readLine().orEmpty().trim()
                        if (line.startsWith("acestream:", ignoreCase = true)) LaunchLinks.pending.value = line
                        focusRequests.value++
                    }
                } catch (_: Exception) {
                }
            }
        }
        return true
    }

    /** Sends the link (or an empty line to just focus) to the running instance. */
    fun forwardToPrimary(link: String?): Boolean = try {
        Socket(loopback, PORT).use { it.getOutputStream().apply { write(((link ?: "") + "\n").toByteArray()); flush() } }
        true
    } catch (_: Exception) {
        false
    }
}
