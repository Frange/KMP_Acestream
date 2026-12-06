package com.frange.kmpacestream.presentation.main

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL

/** What the seek bar renders. All times are ms on the engine's retained-media timeline. */
data class TimeshiftUiState(
    val supported: Boolean = false,
    val startMs: Long = 0,
    val endMs: Long = 0,
    val positionMs: Long = 0,
    val isLive: Boolean = true,
    val busy: Boolean = false,
    val message: String? = null
) {
    val behindLiveMs: Long get() = if (isLive) 0 else (endMs - positionMs).coerceAtLeast(0)
    val canSeek: Boolean get() = supported && endMs - startMs > 2_000
}

/** Client for the Outpace timeshift commands exposed behind `command_url`. */
class TimeshiftClient(private val commandUrl: String) {
    data class Status(val startMs: Long?, val endMs: Long?, val generation: Long, val live: Boolean)
    data class View(
        val playbackUrl: String, val generation: Long, val live: Boolean,
        val snapshotStartMs: Long?, val snapshotEndMs: Long?
    )

    fun status(): Status? {
        val r = call("timeshift_status") ?: return null
        val hist = r["history"] as? JsonObject
        val view = r["view"] as? JsonObject
        return Status(
            startMs = hist?.long("seekable_start_ms"),
            endMs = hist?.long("end_ms"),
            generation = view?.long("generation") ?: 0,
            live = (view?.get("mode") as? JsonPrimitive)?.contentOrNull != "replay"
        )
    }

    fun seek(positionMs: Long, generation: Long): View? =
        view(call("timeshift_seek", "position_ms=$positionMs&generation=$generation"))

    fun live(generation: Long): View? = view(call("timeshift_live", "generation=$generation"))

    fun stop() {
        runCatching { call("stop") }
    }

    private fun view(r: JsonObject?): View? {
        r ?: return null
        val url = (r["playback_url"] as? JsonPrimitive)?.contentOrNull ?: return null
        val view = r["view"] as? JsonObject
        val snap = view?.get("snapshot") as? JsonObject
        return View(
            playbackUrl = url,
            generation = view?.long("generation") ?: 0,
            live = (view?.get("mode") as? JsonPrimitive)?.contentOrNull != "replay",
            snapshotStartMs = snap?.long("start_ms"),
            snapshotEndMs = snap?.long("end_ms")
        )
    }

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }

    /** Returns the `response` object, or null when the engine answered with an in-band error. */
    private fun call(method: String, extra: String = ""): JsonObject? = try {
        val sep = if (commandUrl.contains('?')) "&" else "?"
        val c = URL("$commandUrl${sep}method=$method${if (extra.isEmpty()) "" else "&$extra"}")
            .openConnection() as HttpURLConnection
        c.connectTimeout = 2_000
        c.readTimeout = 5_000
        val body = c.inputStream.bufferedReader().use { it.readText() }
        c.disconnect()
        val root: JsonElement = Json.parseToJsonElement(body)
        val obj = root.jsonObject
        val err = obj["error"]
        if (err != null && err !is kotlinx.serialization.json.JsonNull) null else obj["response"] as? JsonObject
    } catch (_: Exception) {
        null
    }
}
