package com.frange.zigurat.presentation.main

import androidx.compose.ui.graphics.ImageBitmap
import com.frange.zigurat.presentation.components.decodeImageBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Downloads channel logos once, keeps them on disk and in a small memory cache. */
object LogoLoader {
    private const val MAX_BYTES = 2 * 1024 * 1024
    private val memory = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 200
    }
    private val failed = HashSet<String>()

    private fun fileFor(url: String): File {
        val name = MessageDigest.getInstance("MD5").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(StreamFavoritesManager.cacheDir(), name)
    }

    suspend fun load(url: String): ImageBitmap? {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        synchronized(memory) { memory[url]?.let { return it } }
        synchronized(failed) { if (url in failed) return null }
        return withContext(Dispatchers.IO) {
            val bitmap = try {
                val f = fileFor(url)
                val bytes = if (f.exists()) f.readBytes() else download(url)?.also { runCatching { f.writeBytes(it) } }
                bytes?.let { decodeImageBytes(it, 128) }
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) synchronized(memory) { memory[url] = bitmap }
            else synchronized(failed) { failed += url }
            bitmap
        }
    }

    /**
     * A logo drawn in white or very light colors on a transparent background disappears on a light circle.
     * Returns true when most of its visible pixels are light (a logo that carries its own background is left alone).
     */
    fun needsDarkBackdrop(img: ImageBitmap): Boolean {
        val w = img.width
        val h = img.height
        if (w <= 0 || h <= 0) return false
        return try {
            val px = IntArray(w * h)
            img.readPixels(px, 0, 0, w, h)
            var opaque = 0
            var transparent = 0
            var light = 0.0
            for (p in px) {
                val a = p ushr 24
                if (a < 40) { transparent++; continue }
                opaque++
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                light += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            }
            opaque > 0 && transparent >= px.size * 0.15 && light / opaque > 0.7
        } catch (_: Throwable) {
            false
        }
    }

    private fun download(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 4000
        c.readTimeout = 6000
        c.instanceFollowRedirects = true
        return try {
            if (c.responseCode !in 200..299) return null
            val out = java.io.ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_BYTES) return null
                }
            }
            out.toByteArray()
        } finally {
            c.disconnect()
        }
    }
}
