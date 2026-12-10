package com.frange.zigurat.relay

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.Executors

/** Bytes written by ffmpeg, kept for the TV to read at its own pace (a window of the most recent ones). */
class Ring(private val cap: Int) {
    private val data = ByteArray(cap)
    private val lock = Object()
    @Volatile var head = 0L          // total bytes written
        private set
    @Volatile var closed = false
        private set

    fun write(b: ByteArray, n: Int) = synchronized(lock) {
        var off = 0
        while (off < n) {
            val at = (head % cap).toInt()
            val k = minOf(n - off, cap - at)
            System.arraycopy(b, off, data, at, k)
            head += k; off += k
        }
        lock.notifyAll()
    }

    fun close() = synchronized(lock) { closed = true; lock.notifyAll() }

    fun oldest(): Long = maxOf(0L, head - cap + cap / 8)

    /** Copies up to [len] bytes at [pos] into [out]; waits for data. -1 when the reader fell off the window or the stream ended. */
    fun read(pos: Long, out: ByteArray, len: Int): Int = synchronized(lock) {
        while (pos >= head) {
            if (closed) return -1
            lock.wait(500)
        }
        if (pos < head - cap + cap / 16) return -1
        val n = minOf(len.toLong(), head - pos).toInt()
        var off = 0
        while (off < n) {
            val at = ((pos + off) % cap).toInt()
            val k = minOf(n - off, cap - at)
            System.arraycopy(data, at, out, off, k)
            off += k
        }
        n
    }
}

/**
 * One ffmpeg process feeding an HTTP endpoint on the local network.
 * One source is remuxed untouched; two sources become a single 1280x720 canvas, side by side.
 */
class Relay(
    private val ffmpeg: File,
    private val urls: List<String>,
    private val mosaic: Boolean,
    private val bufferSeconds: Int
) {
    private val ring = Ring(96 * 1024 * 1024)
    private var proc: Process? = null
    private var server: HttpServer? = null
    private val started = System.currentTimeMillis()
    private val errTail = ArrayDeque<String>()
    @Volatile var port = 0
        private set

    val lastError: String get() = synchronized(errTail) { errTail.lastOrNull().orEmpty() }
    val alive: Boolean get() = !stopped && (proc?.isAlive == true || restarts in 1..20)

    /** Seconds of video received so far (data is read in real time from a live source). */
    fun bufferedSeconds(): Double = (System.currentTimeMillis() - started) / 1000.0

    private fun command(): List<String> {
        val c = mutableListOf(ffmpeg.absolutePath, "-hide_banner", "-loglevel", "warning", "-nostdin")
        if (mosaic) {
            // -re reads each input at its own pace, so a backlog of segments is not replayed at full speed
            urls.forEach { c += listOf("-re", "-i", it) }
            val cell = "scale=640:360:force_original_aspect_ratio=decrease,pad=640:360:(ow-iw)/2:(oh-ih)/2:black"
            c += listOf(
                "-filter_complex",
                "[0:v]setpts=PTS-STARTPTS,$cell[l];[1:v]setpts=PTS-STARTPTS,$cell[r];" +
                    "[l][r]hstack=inputs=2,pad=1280:720:0:180:black,fps=25[v]",
                "-map", "[v]", "-map", "0:a:0?",
                "-c:v", "libx264", "-preset", "veryfast", "-tune", "zerolatency", "-pix_fmt", "yuv420p",
                "-b:v", "3500k", "-maxrate", "3500k", "-bufsize", "7000k", "-g", "50",
                "-c:a", "aac", "-b:a", "128k", "-ac", "2"
            )
        } else {
            c += listOf("-re", "-fflags", "+genpts+discardcorrupt", "-reconnect", "1", "-reconnect_streamed", "1", "-reconnect_delay_max", "5", "-rw_timeout", "20000000", "-i", urls.first(), "-map", "0:v:0?", "-map", "0:a:0?", "-c", "copy")
        }
        c += listOf("-f", "mpegts", "-mpegts_flags", "+resend_headers", "-pat_period", "0.2", "pipe:1")
        return c
    }

    @Volatile private var stopped = false
    @Volatile private var restarts = 0

    private fun log(msg: String) = runCatching {
        val f = File(System.getProperty("user.home"), ".zigurat/relay.log")
        f.parentFile.mkdirs()
        if (f.length() > 200_000) f.writeText("")
        f.appendText("${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(java.util.Date())} $msg\n")
    }

    /** Starts ffmpeg and keeps it going: when the source hiccups and ffmpeg exits, it is started again (up to 20 times). */
    private fun launch() {
        val p = ProcessBuilder(command()).redirectErrorStream(false).start()
        proc = p
        Thread {
            p.inputStream.use { inp ->
                val buf = ByteArray(64 * 1024)
                while (true) { val n = inp.read(buf); if (n < 0) break; ring.write(buf, n) }
            }
            val code = runCatching { p.waitFor() }.getOrDefault(-1)
            log("ffmpeg ended (code $code, restarts $restarts): $lastError")
            if (!stopped && restarts < 20) {
                restarts++
                Thread.sleep(1000)
                if (!stopped) runCatching { launch() }.onFailure { log("restart failed: ${it.message}"); ring.close() }
            } else ring.close()
        }.apply { isDaemon = true; name = "relay-out" }.start()
        Thread {
            p.errorStream.bufferedReader().forEachLine { l -> synchronized(errTail) { errTail.addLast(l); if (errTail.size > 20) errTail.removeFirst() } }
        }.apply { isDaemon = true; name = "relay-err" }.start()
    }

    fun start(): Int {
        launch()

        val s = HttpServer.create(InetSocketAddress(0), 8)
        s.executor = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
        s.createContext("/") { ex ->
            try {
                ex.responseHeaders.add("Content-Type", "video/mpeg")
                ex.responseHeaders.add("transferMode.dlna.org", "Streaming")
                ex.responseHeaders.add("Cache-Control", "no-cache")
                ex.responseHeaders.add("Connection", "close")
                if (ex.requestMethod.equals("HEAD", true)) { ex.sendResponseHeaders(200, -1); return@createContext }
                ex.sendResponseHeaders(200, 0)
                // A first connection starts at the very beginning; a reconnection starts one buffer behind live
                val lag = ((ring.head / maxOf(1.0, bufferedSeconds())) * bufferSeconds).toLong()
                var pos = if (!firstServed) ring.oldest() else maxOf(ring.oldest(), ring.head - lag)
                firstServed = true
                pos -= pos % 188
                ex.responseBody.use { out ->
                    val buf = ByteArray(16 * 1024)
                    // The TV must not be fed faster than the video plays: after a short head start, hand data out
                    // at slightly above the stream's own bitrate (a TV that gets it all at once races ahead and stalls)
                    val t0 = System.nanoTime()
                    var sent = 0L
                    while (true) {
                        // Never get closer to live than most of the cushion: that reserve is what covers a source hiccup
                        val rateNow = maxOf(250_000.0, ring.head / maxOf(1.0, bufferedSeconds()))
                        val reserve = (rateNow * bufferSeconds * 0.6).toLong()
                        if (!ring.closed && ring.head - pos < reserve) { Thread.sleep(100); continue }
                        val n = ring.read(pos, buf, buf.size)
                        if (n < 0) break
                        out.write(buf, 0, n); pos += n; sent += n
                        val rate = maxOf(250_000.0, ring.head / maxOf(1.0, bufferedSeconds())) * 1.3   // bytes per second
                        val allowed = rate * ((System.nanoTime() - t0) / 1e9 + 4.0)                      // 4 s head start
                        if (sent > allowed) Thread.sleep(((sent - allowed) / rate * 1000).toLong().coerceIn(1, 500))
                    }
                }
            } catch (_: Exception) {
            } finally { ex.close() }
        }
        s.start()
        server = s
        port = s.address.port
        return port
    }

    @Volatile private var firstServed = false

    fun stop() {
        stopped = true
        log("relay stopped")
        runCatching { server?.stop(0) }
        runCatching { proc?.destroy(); Thread.sleep(200); if (proc?.isAlive == true) proc?.destroyForcibly() }
        ring.close()
    }
}
