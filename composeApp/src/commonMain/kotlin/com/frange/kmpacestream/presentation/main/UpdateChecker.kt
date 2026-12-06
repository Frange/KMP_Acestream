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

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://api.github.com/repos/${AppInfo.REPO}/releases/latest").openConnection()
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val body = conn.getInputStream().bufferedReader().use { it.readText() }
            val o = Json.parseToJsonElement(body).jsonObject
            fun str(k: String) = (o[k] as? JsonPrimitive)?.content.orEmpty()
            val tag = str("tag_name")
            if (tag.isBlank() || !isNewer(tag, AppInfo.VERSION)) return@withContext null
            val key = platformKeyword()
            val asset = (o["assets"] as? JsonArray).orEmpty()
                .mapNotNull { it as? JsonObject }
                .firstOrNull { key.isNotEmpty() && (it["name"] as? JsonPrimitive)?.content.orEmpty().lowercase().contains(key) }
            UpdateInfo(
                version = tag.removePrefix("v"),
                pageUrl = str("html_url"),
                downloadUrl = (asset?.get("browser_download_url") as? JsonPrimitive)?.content,
                notes = str("body").take(400)
            )
        } catch (_: Exception) {
            null
        }
    }
}
