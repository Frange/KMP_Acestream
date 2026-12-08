package com.frange.zigurat.presentation.components

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * Local pass-through for web streams (HLS). VLC asks servers for compressed answers and then fails to read
 * compressed playlists ("deflate"), so those channels never start. Everything goes through here instead:
 * the request is made uncompressed, playlists are rewritten so their entries also come through the proxy,
 * and the rest (video segments) is copied as it is.
 */
object HlsProxy {
    private val server: HttpServer by lazy {
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/p") { ex -> try { handle(ex) } catch (_: Throwable) { runCatching { ex.sendResponseHeaders(502, -1) } } finally { ex.close() } }
            executor = Executors.newCachedThreadPool { r -> Thread(r, "hls-proxy").apply { isDaemon = true } }
            start()
        }
    }

    /** Address VLC should open instead of [url]; local addresses (the engine) are left alone. */
    fun wrap(url: String): String {
        if (!(url.startsWith("http://") || url.startsWith("https://"))) return url
        val host = runCatching { URL(url).host }.getOrDefault("")
        if (host == "127.0.0.1" || host == "localhost") return url
        return "http://127.0.0.1:${server.address.port}/p?u=" + URLEncoder.encode(url, "UTF-8")
    }

    /** Makes every entry of a playlist absolute and routed through the proxy. */
    internal fun rewrite(playlist: String, base: String, wrapper: (String) -> String = ::wrap): String {
        fun abs(ref: String) = runCatching { URL(URL(base), ref.trim()).toString() }.getOrDefault(ref.trim())
        val uriAttr = Regex("URI=\"([^\"]+)\"")
        return playlist.lineSequence().joinToString("\n") { line ->
            when {
                line.isBlank() -> line
                line.startsWith("#") -> uriAttr.replace(line) { "URI=\"" + wrapper(abs(it.groupValues[1])) + "\"" }
                else -> wrapper(abs(line))
            }
        }
    }

    private fun handle(ex: HttpExchange) {
        val target = URLDecoder.decode(ex.requestURI.rawQuery.orEmpty().removePrefix("u="), "UTF-8")
        val c = URL(target).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("Accept-Encoding", "identity")
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Safari/537.36")
        ex.requestHeaders.getFirst("Range")?.let { c.setRequestProperty("Range", it) }
        val code = c.responseCode
        var body: InputStream = (if (code >= 400) c.errorStream else c.inputStream) ?: InputStream.nullInputStream()
        // some servers compress even when asked not to
        when (c.contentEncoding?.lowercase()) {
            "gzip" -> body = GZIPInputStream(body)
            "deflate" -> body = InflaterInputStream(body, Inflater(false))
        }
        val type = c.contentType.orEmpty()
        val path = c.url.path.lowercase()
        val playlist = code < 400 && (type.contains("mpegurl", true) || path.endsWith(".m3u8") || path.endsWith(".m3u"))
        body.use { input ->
            if (playlist) {
                val out = rewrite(input.readBytes().toString(Charsets.UTF_8), c.url.toString()).toByteArray()
                ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
                ex.responseHeaders.add("Cache-Control", "no-cache")
                ex.sendResponseHeaders(code, if (out.isEmpty()) -1 else out.size.toLong())
                if (out.isNotEmpty()) ex.responseBody.use { it.write(out) }
            } else {
                if (type.isNotBlank()) ex.responseHeaders.add("Content-Type", type)
                c.getHeaderField("Content-Range")?.let { ex.responseHeaders.add("Content-Range", it) }
                val len = if (c.contentEncoding == null) c.contentLengthLong else -1L
                if (ex.requestMethod == "HEAD") { ex.sendResponseHeaders(code, -1); return }
                ex.sendResponseHeaders(code, if (len > 0) len else 0)
                ex.responseBody.use { input.copyTo(it, 64 * 1024) }
            }
        }
        c.disconnect()
    }
}
