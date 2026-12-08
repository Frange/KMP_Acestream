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
        assertEquals(1, items.size)
        assertEquals("https://example.com/a.m3u8", items[0].id)
        assertEquals("Canal Uno", items[0].channel)
        assertEquals("Generalistas", items[0].group)
        assertEquals("https://example.com/a.m3u8", cleanContentId(items[0].id))
    }
}
