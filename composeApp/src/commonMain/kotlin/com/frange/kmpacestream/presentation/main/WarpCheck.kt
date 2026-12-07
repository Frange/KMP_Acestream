package com.frange.kmpacestream.presentation.main

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tells whether this device is currently going through Cloudflare WARP (the 1.1.1.1 app),
 * using Cloudflare's own diagnostic page. It does not start or configure anything.
 */
object WarpCheck {
    const val INFO_URL = "https://one.one.one.one/"

    /** true = WARP on, false = off, null = could not tell (offline, blocked). */
    suspend fun isOn(): Boolean? = withContext(Dispatchers.IO) {
        try {
            val c = URL("https://www.cloudflare.com/cdn-cgi/trace").openConnection() as HttpURLConnection
            c.connectTimeout = 4000
            c.readTimeout = 4000
            try {
                if (c.responseCode !in 200..299) return@withContext null
                val text = c.inputStream.bufferedReader().use { it.readText() }
                val warp = text.lineSequence().firstOrNull { it.startsWith("warp=") }?.substringAfter('=')?.trim()
                warp != null && warp != "off"
            } finally {
                c.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }
}
