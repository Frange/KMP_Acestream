package com.frange.kmpacestream.presentation.main

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.net.URL

data class UpdateInfo(val version: String, val pageUrl: String, val downloadUrl: String?, val notes: String)

/** Looks up the latest GitHub release and reports it when it is newer than [AppInfo.VERSION]. */
object UpdateChecker {
    private fun platformKeyword(): String {
        val vm = System.getProperty("java.vm.name").orEmpty()
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            vm.contains("Dalvik", true) || System.getProperty("java.vendor").orEmpty().contains("Android", true) -> "android"
            os.contains("win") -> "windows"
            os.contains("mac") -> "macos"
            else -> ""
        }
    }

    private fun parts(v: String) = v.trim().removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }

    internal fun isNewer(remote: String, local: String): Boolean {
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Outcome of a lookup: a newer release, nothing newer, or no answer from GitHub. */
    sealed class Result {
        data class Newer(val info: UpdateInfo) : Result()
        object UpToDate : Result()
        object Failed : Result()
    }

    private fun assetUrl(tag: String): String? {
        val key = platformKeyword()
        return if (key.isEmpty()) null else "https://github.com/${AppInfo.REPO}/releases/download/$tag/Zigurat-Player-$key.${if (key == "android") "apk" else "zip"}"
    }

    /** GitHub's API allows few anonymous calls per IP (shared addresses such as WARP or a VPN hit it fast). */
    private fun viaApi(): UpdateInfo? {
        val conn = URL("https://api.github.com/repos/${AppInfo.REPO}/releases/latest").openConnection()
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "Zigurat-Player")
        val body = conn.getInputStream().bufferedReader().use { it.readText() }
        val o = Json.parseToJsonElement(body).jsonObject
        fun str(k: String) = (o[k] as? JsonPrimitive)?.content.orEmpty()
        val tag = str("tag_name")
        if (tag.isBlank()) error("no tag")
        val key = platformKeyword()
        val asset = (o["assets"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .firstOrNull { key.isNotEmpty() && (it["name"] as? JsonPrimitive)?.content.orEmpty().lowercase().contains(key) }
        return UpdateInfo(
            version = tag.removePrefix("v"),
            pageUrl = str("html_url"),
            downloadUrl = (asset?.get("browser_download_url") as? JsonPrimitive)?.content ?: assetUrl(tag),
            notes = str("body").take(400)
        )
    }

    /** Fallback without the API: /releases/latest redirects to /releases/tag/<tag>. */
    private fun viaRedirect(): UpdateInfo? {
        val c = URL("https://github.com/${AppInfo.REPO}/releases/latest").openConnection() as java.net.HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 6000
        c.readTimeout = 6000
        c.setRequestProperty("User-Agent", "Zigurat-Player")
        try {
            val loc = c.getHeaderField("Location") ?: error("no redirect")
            val tag = loc.substringAfterLast("/tag/", "").substringBefore('?').trim()
            if (tag.isBlank()) error("no tag")
            return UpdateInfo(tag.removePrefix("v"), "https://github.com/${AppInfo.REPO}/releases/tag/$tag", assetUrl(tag), "")
        } finally {
            c.disconnect()
        }
    }

    suspend fun lookup(): Result = withContext(Dispatchers.IO) {
        val info = try { viaApi() } catch (_: Exception) {
            try { viaRedirect() } catch (_: Exception) { null }
        } ?: return@withContext Result.Failed
        if (isNewer(info.version, AppInfo.VERSION)) Result.Newer(info) else Result.UpToDate
    }

    suspend fun check(): UpdateInfo? = (lookup() as? Result.Newer)?.info
}
