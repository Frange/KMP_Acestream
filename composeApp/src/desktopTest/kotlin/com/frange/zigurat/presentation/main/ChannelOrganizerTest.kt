package com.frange.zigurat.presentation.main

import com.frange.zigurat.shared.domain.model.StreamItem
import kotlin.test.Test
import kotlin.test.assertEquals

class ChannelOrganizerTest {
    private fun run(vararg names: Pair<String, String>): List<Pair<String, String>> {
        val lib = names.mapIndexed { i, (g, n) -> StreamItem(id = "%040d".format(i + 1), name = n, group = g) }
        return ChannelOrganizer.organize(lib).items.map { it.group to it.channel }
    }

    @Test fun variantsOfTheSameChannelJoin() {
        val r = run(
            "LA LIGA" to "M+ LaLiga 720p *", "LA LIGA" to "M+ LaLiga 1080p **", "Movistar+ LaLiga" to "M+ LALIGA (Opción 1)",
            "Movistar+ LaLiga" to "Movistar+ LaLiga", "LA LIGA" to "M+ LaLiga 2 720p **", "Movistar+ LaLiga" to "M+ LALIGA 2 (Opción 2)"
        )
        assertEquals(setOf("M+ LaLiga 1", "M+ LaLiga 2"), r.map { it.second }.toSet())
        assertEquals(setOf("LA LIGA"), r.map { it.first }.toSet())
    }

    @Test fun championsAndDazn() {
        val r = run(
            "C" to "M+ Liga de Campeones 1080p *", "C" to "M+ L. de Campeones (Opción 1)", "C" to "M+ L. de Campeones 2 (Opción 1)",
            "D" to "DAZN 1 720p *", "D" to "DAZN 2 - Opción 2", "D" to "DAZN 2 1080p **", "D" to "Dazn MotoGP 720p **", "D" to "DAZN MotoGP (Opción 2)"
        )
        assertEquals(listOf("M+ L. de Campeones 1", "M+ L. de Campeones 1", "M+ L. de Campeones 2"), r.take(3).map { it.second })
        assertEquals(listOf("DAZN 1", "DAZN 2", "DAZN 2"), r.drop(3).take(3).map { it.second })
        assertEquals(1, r.drop(6).map { it.second }.distinct().size)
    }

    @Test fun singleChannelsKeepPlainName() {
        val r = run("T" to "Antena 3 - Opción 1", "T" to "Antena 3", "T" to "Teledeporte 1080p *", "T" to "Teledeporte")
        assertEquals(listOf("Antena 3", "Antena 3", "Teledeporte", "Teledeporte"), r.map { it.second })
    }
}
