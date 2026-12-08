package com.frange.zigurat.presentation.main

import com.frange.zigurat.shared.domain.model.StreamItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Serializes the library as JSON that [StreamImporter] reads back unchanged
 * (channels are written in group order, so group order survives a round trip).
 */
object StreamExporter {
    private val pretty = Json { prettyPrint = true }

    fun toJson(library: List<StreamItem>, groupOrder: List<String>, updatedAt: Long? = null): String {
        val ordered = groupOrder.flatMap { g -> library.filter { it.group == g } } +
            library.filter { it.group.isBlank() || it.group !in groupOrder }
        val root: JsonObject = buildJsonObject {
            put("app", "Zigurat Player")
            put("version", 1)
            // When the list was last uploaded to the home server (epoch milliseconds)
            if (updatedAt != null) put("updated", updatedAt)
            put("groups", JsonArray(groupOrder.map { JsonPrimitive(it) }))
            put("channels", buildJsonArray {
                ordered.distinctBy { it.id }.forEach { c ->
                    add(buildJsonObject {
                        put("title", c.name)
                        put("hash", c.id)
                        if (c.channel.isNotBlank()) put("channel", c.channel)
                        if (c.group.isNotBlank()) put("group", c.group)
                        if (c.logo.isNotBlank()) put("logo", c.logo)
                        if (c.isFavorite) put("favorite", true)
                        if (c.verified) put("verified", true)
                        if (c.failures > 0) put("failures", c.failures)
                        if (c.speed > 0) put("speed", c.speed)
                    })
                }
            })
        }
        return pretty.encodeToString(JsonObject.serializer(), root)
    }
}
