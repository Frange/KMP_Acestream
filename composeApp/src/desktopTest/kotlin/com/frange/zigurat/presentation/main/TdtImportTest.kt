package com.frange.zigurat.presentation.main

import kotlin.test.Test
import kotlin.test.assertEquals

class TdtImportTest {
    @Test
    fun readsOnlyPlayableHlsOptions() {
        val json = """{"countries":[{"name":"X","ambits":[{"name":"Generalistas","channels":[
            {"name":"Canal Uno","logo":"https://example.com/l.png","options":[
              {"format":"m3u8","url":"https://example.com/a.m3u8"},
              {"format":"m3u8","url":"https://example.com/b.m3u8?id=[DEVICE_ID]"},
              {"format":"youtube","url":"https://example.com/yt"}]}]}]}]}"""
        val items = StreamImporter.parse(json)
        assertEquals(2, items.size)
        assertEquals("https://example.com/a.m3u8", items[0].id)
        assertEquals("Canal Uno", items[0].channel)
        assertEquals("Generalistas", items[0].group)
        assertEquals("https://example.com/a.m3u8", cleanContentId(items[0].id))
        val r = resolveStreamUrl("https://example.com/p.m3u8?a=[LMT]&did=[DEVICE_ID]&ip=[IP]")
        assert(r.startsWith("https://example.com/p.m3u8?a=0&did=") && r.endsWith("&ip=") && '[' !in r)
    }
}

class ExportRoundTripTest {
    @Test
    fun webLinksSurviveExportAndImport() {
        val items = listOf(
            com.frange.zigurat.shared.domain.model.StreamItem(id = "a".repeat(40), name = "Ace", channel = "Ace", group = "G"),
            com.frange.zigurat.shared.domain.model.StreamItem(id = "https://example.com/live/playlist.m3u8?x=1", name = "Web", channel = "Web", group = "G")
        )
        val back = StreamImporter.parse(StreamExporter.toJson(items, listOf("G")))
        kotlin.test.assertEquals(items.map { it.id }, back.map { it.id })
    }
}
