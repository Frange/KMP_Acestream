package com.frange.kmpacestream.presentation.main

import com.frange.kmpacestream.shared.domain.model.StreamItem
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** Local persistence for the channel library (favorites.json) and recents (recents.json). */
object StreamFavoritesManager {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val appDir: File
        get() = File(System.getProperty("user.home") ?: ".", ".kmpacestream").apply { mkdirs() }

    private val libraryFile get() = File(appDir, "favorites.json")
    private val recentsFile get() = File(appDir, "recents.json")

    fun loadFavorites(): List<StreamItem> = load(libraryFile).distinctBy { it.id }
    fun saveFavorites(items: List<StreamItem>) = save(libraryFile, items.distinctBy { it.id })
    fun loadRecents(): List<StreamItem> = load(recentsFile).distinctBy { it.id }.take(30)
    fun saveRecents(items: List<StreamItem>) = save(recentsFile, items.distinctBy { it.id }.take(30))

    private fun load(file: File): List<StreamItem> = try {
        if (file.exists()) json.decodeFromString(ListSerializer(StreamItem.serializer()), file.readText())
        else emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun save(file: File, items: List<StreamItem>) {
        try {
            file.writeText(json.encodeToString(ListSerializer(StreamItem.serializer()), items))
        } catch (_: Exception) {
        }
    }
}
