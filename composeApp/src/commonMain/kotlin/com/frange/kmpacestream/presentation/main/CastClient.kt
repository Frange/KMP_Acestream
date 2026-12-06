package com.frange.kmpacestream.presentation.main

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the engine's own casting API (DLNA/UPnP renderers: most smart TVs).
 * The engine must run with OUTPACE_ENABLE_CAST=1 and a LAN bind address; see Ajustes.
 */
object CastClient {
    data class Target(val id: String, val name: String)

    /** Targets currently receiving a stream (id -> channel name), kept while the app runs. */
    val active = androidx.compose.runtime.mutableStateMapOf<String, String>()

    private const val BASE = "http://127.0.0.1:6878/cast/targets"

    private fun errorText(code: Int, body: String): String {
        val msg = try {
            (Json.parseToJsonElement(body).jsonObject["message"] as? JsonPrimitive)?.contentOrNull
        } catch (_: Exception) {
            null
        }
        return msg ?: "HTTP $code"
    }

    private fun request(url: String, method: String, body: String?, timeoutMs: Int): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 3000
        c.readTimeout = timeoutMs
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        try {
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error(errorText(code, text))
            return text
        } finally {
            c.disconnect()
        }
    }

    suspend fun targets(refresh: Boolean): kotlin.Result<List<Target>> = withContext(Dispatchers.IO) {
        runCatching {
            val text = request(if (refresh) "$BASE?refresh=1" else BASE, "GET", null, 15_000)
            val arr = Json.parseToJsonElement(text).jsonObject["targets"] as? JsonArray ?: JsonArray(emptyList())
            arr.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val id = (o["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                Target(id, (o["name"] as? JsonPrimitive)?.contentOrNull?.ifBlank { null } ?: id)
            }
        }
    }

    suspend fun play(targetId: String, contentId: String): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            request("$BASE/$targetId/play", "POST", """{"network":"ace","id":"$contentId"}""", 45_000)
            Unit
        }
    }

    suspend fun stop(targetId: String): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            request("$BASE/$targetId/stop", "POST", "{}", 15_000)
            Unit
        }
    }
}
