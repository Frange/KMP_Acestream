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

/** Reads and writes the shared channel list on a home server (see /server in the repository). */
object LibrarySync {
    const val DEFAULT_PORT = 8787

    /** Accepts `192.168.1.7`, `192.168.1.7:9000` or a full URL; returns the library URL or null if blank. */
    fun urlFor(input: String): String? {
        val t = input.trim()
        if (t.isBlank()) return null
        var u = if (t.contains("://")) t else "http://$t"
        val hostPart = u.substringAfter("://").substringBefore("/")
        if (!hostPart.contains(":")) u = u.replaceFirst(hostPart, "$hostPart:$DEFAULT_PORT")
        return if (u.substringAfter("://").contains("/")) u else "$u/library.json"
    }

    /** Downloads the list. Fails (without side effects) when the server is not reachable. */
    suspend fun fetch(input: String): kotlin.Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = urlFor(input) ?: error("Sin dirección")
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 2500
            c.readTimeout = 5000
            try {
                if (c.responseCode !in 200..299) error("El servidor respondió ${c.responseCode}")
                c.inputStream.bufferedReader().use { it.readText() }
            } finally {
                c.disconnect()
            }
        }
    }

    suspend fun push(input: String, json: String): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = urlFor(input) ?: error("Sin dirección")
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 2500
            c.readTimeout = 5000
            c.requestMethod = "PUT"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            try {
                c.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                if (c.responseCode !in 200..299) error("El servidor respondió ${c.responseCode}")
            } finally {
                c.disconnect()
            }
        }
    }

    /** Group names in the order stored in an exported list (empty if the file has no `groups`). */
    fun groupOrder(json: String): List<String> = try {
        val arr = Json.parseToJsonElement(json).jsonObject["groups"] as? JsonArray
        arr.orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
    } catch (_: Exception) {
        emptyList()
    }

    fun fingerprint(json: String): String = json.hashCode().toString() + ":" + json.length
}
