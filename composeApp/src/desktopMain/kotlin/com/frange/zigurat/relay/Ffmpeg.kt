package com.frange.zigurat.relay

import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Finds ffmpeg (previously downloaded, or installed on the system) and downloads a pinned build when missing. */
object Ffmpeg {
    private val dir = File(System.getProperty("user.home"), ".zigurat/ffmpeg")
    private val isWindows = System.getProperty("os.name").lowercase().contains("win")
    private val isMac = System.getProperty("os.name").lowercase().contains("mac")
    private val exeName = if (isWindows) "ffmpeg.exe" else "ffmpeg"

    /** Pinned downloads. A platform without a pin falls back to an ffmpeg installed on the system. */
    private data class Pin(val url: String, val sha256: String, val entry: String)
    private val pin: Pin? = when {
        isMac -> Pin(
            "https://evermeet.cx/ffmpeg/ffmpeg-7.1.1.zip",
            "8d7917c1cebd7a29e68c0a0a6cc4ecc3fe05c7fffed958636c7018b319afdda4", "ffmpeg"
        )
        else -> null
    }

    private fun works(f: File): Boolean = try {
        if (!f.canExecute()) false else {
            val p = ProcessBuilder(f.absolutePath, "-hide_banner", "-encoders").redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor() == 0 && out.contains("libx264")
        }
    } catch (_: Exception) {
        false
    }

    fun find(): File? {
        File(dir, exeName).takeIf { works(it) }?.let { return it }
        val names = if (isWindows) listOf("ffmpeg.exe") else listOf("ffmpeg")
        val folders = (System.getenv("PATH").orEmpty().split(File.pathSeparator) +
            listOf("/usr/local/bin", "/opt/homebrew/bin", "/usr/bin", "C:\\ProgramData\\chocolatey\\bin", "C:\\ffmpeg\\bin"))
            .filter { it.isNotBlank() }.distinct()
        for (d in folders) for (n in names) File(d, n).takeIf { it.isFile && works(it) }?.let { return it }
        return null
    }

    /** Downloads and verifies the pinned build; null when this platform has none. Throws on a failed check. */
    fun download(onProgress: (Int) -> Unit): File? {
        val p = pin ?: return null
        dir.mkdirs()
        val zip = File(dir, "download.zip")
        val md = MessageDigest.getInstance("SHA-256")
        val c = URL(p.url).openConnection()
        c.connectTimeout = 15000; c.readTimeout = 60000
        val total = c.contentLengthLong
        var done = 0L
        c.getInputStream().use { inp -> zip.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = inp.read(buf); if (n < 0) break
                out.write(buf, 0, n); md.update(buf, 0, n); done += n
                if (total > 0) onProgress((done * 100 / total).toInt())
            }
        } }
        val sum = md.digest().joinToString("") { "%02x".format(it) }
        if (sum != p.sha256) { zip.delete(); error("ffmpeg download failed its SHA-256 check") }
        val target = File(dir, exeName)
        ZipInputStream(zip.inputStream()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (!e.isDirectory && e.name.substringAfterLast('/') == p.entry) { target.outputStream().use { z.copyTo(it) }; break }
            }
        }
        zip.delete()
        target.setExecutable(true)
        return target.takeIf { works(it) }
    }
}
