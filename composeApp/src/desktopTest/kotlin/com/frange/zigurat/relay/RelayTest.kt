package com.frange.zigurat.relay

import java.io.File
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertTrue

class RelayTest {
    private val ff = Ffmpeg.find()

    /** A live-ish test source: ffmpeg serving a test pattern over HTTP as MPEG-TS (one client). */
    private fun source(port: Int, size: String, rate: Int): Process = ProcessBuilder(
        ff!!.absolutePath, "-hide_banner", "-loglevel", "error", "-re",
        "-f", "lavfi", "-i", "testsrc2=size=$size:rate=$rate", "-f", "lavfi", "-i", "sine=frequency=440",
        "-c:v", "libx264", "-preset", "ultrafast", "-tune", "zerolatency", "-c:a", "aac", "-t", "60",
        "-f", "mpegts", "-listen", "1", "http://127.0.0.1:$port/s.ts"
    ).redirectErrorStream(true).start()

    private fun grab(relay: Relay, bytes: Int): File {
        val out = File.createTempFile("relay", ".ts")
        val c = URL("http://127.0.0.1:${relay.port}/stream.ts").openConnection()
        c.connectTimeout = 3000; c.readTimeout = 15000
        c.getInputStream().use { i -> out.outputStream().use { o ->
            val buf = ByteArray(32 * 1024); var total = 0
            while (total < bytes) { val n = i.read(buf); if (n < 0) break; o.write(buf, 0, n); total += n }
        } }
        return out
    }

    private fun probe(f: File): String {
        val p = ProcessBuilder(File(ff!!.parentFile, "ffprobe").absolutePath, "-v", "error", "-show_entries", "stream=codec_type,codec_name,width,height",
            "-of", "csv=p=0", f.absolutePath).redirectErrorStream(true).start()
        return p.inputStream.bufferedReader().readText().also { p.waitFor() }
    }

    @Test fun mosaicMakesOneCanvas() {
        if (ff == null || !File(ff.parentFile, "ffprobe").exists()) return
        val a = source(19001, "640x360", 25); val b = source(19002, "320x240", 25)
        Thread.sleep(1500)
        val relay = Relay(ff, listOf("http://127.0.0.1:19001/s.ts", "http://127.0.0.1:19002/s.ts"), true, 4)
        try {
            relay.start()
            Thread.sleep(5000)
            assertTrue(relay.alive, "ffmpeg died: " + relay.lastError)
            val f = grab(relay, 400_000)
            val info = probe(f)
            println("PROBE $info")
            f.copyTo(File("/tmp/mosaic.ts"), overwrite = true)
            assertTrue(info.contains("h264,video,1280,720"), info)
            assertTrue(info.contains("aac"), info)
        } finally { relay.stop(); a.destroyForcibly(); b.destroyForcibly() }
    }

    @Test fun singleSourceIsPassedThrough() {
        if (ff == null || !File(ff.parentFile, "ffprobe").exists()) return
        val a = source(19003, "640x360", 25)
        Thread.sleep(1500)
        val relay = Relay(ff, listOf("http://127.0.0.1:19003/s.ts"), false, 4)
        try {
            relay.start()
            Thread.sleep(3000)
            val f = grab(relay, 300_000)
            val info = probe(f)
            println("PROBE $info")
            assertTrue(info.contains("h264,video,640,360"), info)
        } finally { relay.stop(); a.destroyForcibly() }
    }
}
