package com.frange.zigurat

import java.io.File
import javax.swing.SwingUtilities

/**
 * Notices when the window thread stops answering (the app looks frozen) and writes what every thread
 * was doing to ~/.zigurat/hang.log, so a freeze can be diagnosed afterwards.
 */
object HangWatch {
    fun start() {
        Thread({
            var reported = false
            while (true) {
                val answered = java.util.concurrent.atomic.AtomicBoolean(false)
                SwingUtilities.invokeLater { answered.set(true) }
                Thread.sleep(6000)
                if (answered.get()) { reported = false; continue }
                if (reported) continue
                reported = true
                runCatching {
                    val text = buildString {
                        append("==== window thread frozen > 6 s at ").append(java.time.LocalDateTime.now()).append('\n')
                        Thread.getAllStackTraces().forEach { (t, stack) ->
                            append('"').append(t.name).append("\" ").append(t.state).append('\n')
                            stack.forEach { append("    at ").append(it).append('\n') }
                        }
                    }
                    val f = File(System.getProperty("user.home"), ".zigurat/hang.log")
                    f.parentFile.mkdirs()
                    // keep the file small: only the latest reports matter
                    if (f.exists() && f.length() > 400_000) f.delete()
                    f.appendText(text)
                }
            }
        }, "hang-watch").apply { isDaemon = true }.start()
    }
}
