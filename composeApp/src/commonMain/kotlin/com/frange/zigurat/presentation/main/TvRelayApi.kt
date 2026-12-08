package com.frange.zigurat.presentation.main

/** A video to put on a TV: its content id, display name and the engine URL the player is already reading. */
data class RelaySource(val id: String, val name: String, val url: String)

/**
 * Sending to a TV through this app (instead of the engine's direct cast): the app re-streams the video on the
 * local network with a safety buffer against micro-cuts, and can put two videos on one screen (a mosaic).
 * Only the desktop app provides it; Android keeps the engine's direct cast.
 */
interface TvRelayBackend {
    suspend fun discover(): kotlin.Result<List<CastClient.Target>>

    /** [sources] has one video, or two with [mosaic] = true (side by side on a single canvas). */
    suspend fun cast(
        targetId: String, sources: List<RelaySource>, mosaic: Boolean, bufferSeconds: Int, progress: (String) -> Unit
    ): kotlin.Result<Unit>

    suspend fun stop(targetId: String): kotlin.Result<Unit>
}

object TvRelay {
    /** Set by the desktop app at start; null where the engine's own cast is used. */
    var backend: TvRelayBackend? = null
}
