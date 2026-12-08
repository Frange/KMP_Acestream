package com.frange.zigurat.relay

import com.frange.zigurat.presentation.main.CastClient
import com.frange.zigurat.presentation.main.RelaySource
import com.frange.zigurat.presentation.main.TvRelayBackend
import com.frange.zigurat.presentation.main.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class DesktopTvRelay : TvRelayBackend {
    private val renderers = HashMap<String, Dlna.Renderer>()
    private val relays = HashMap<String, Relay>()

    override suspend fun discover(): kotlin.Result<List<CastClient.Target>> = withContext(Dispatchers.IO) {
        runCatching {
            val found = Dlna.discover()
            renderers.clear(); found.forEach { renderers[it.id] = it }
            found.map { CastClient.Target(it.id, it.name) }
        }
    }

    override suspend fun cast(
        targetId: String, sources: List<RelaySource>, mosaic: Boolean, bufferSeconds: Int, progress: (String) -> Unit
    ): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val r = renderers[targetId] ?: error(t("cast_none"))
            stopRelay(targetId)
            var ff = Ffmpeg.find()
            if (ff == null) {
                progress(t("cast_ffmpeg_download", 0))
                ff = Ffmpeg.download { progress(t("cast_ffmpeg_download", it)) } ?: error(t("cast_ffmpeg_missing"))
            }
            val relay = Relay(ff, sources.map { it.url }, mosaic && sources.size > 1, bufferSeconds)
            relay.start()
            relays[targetId] = relay
            // Fill the cushion first, so the TV starts with seconds in reserve
            var waited = 0
            while (waited < bufferSeconds * 2) {
                if (!relay.alive) error(relay.lastError.ifBlank { t("cast_relay_failed") })
                progress(t("cast_buffering", waited / 2, bufferSeconds))
                delay(500); waited++
            }
            if (!relay.alive) error(relay.lastError.ifBlank { t("cast_relay_failed") })
            val url = "http://${Dlna.localAddressToward(r.host)}:${relay.port}/stream.ts"
            Dlna.play(r, url, sources.joinToString(" + ") { it.name })
        }.onFailure { stopRelay(targetId) }
    }

    private fun stopRelay(targetId: String) { relays.remove(targetId)?.stop() }

    override suspend fun stop(targetId: String): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            renderers[targetId]?.let { runCatching { Dlna.stop(it) } }
            stopRelay(targetId)
        }
    }
}
