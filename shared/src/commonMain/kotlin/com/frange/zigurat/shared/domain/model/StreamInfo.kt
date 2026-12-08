package com.frange.zigurat.shared.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class EngineStats(
    val downloadSpeedKbps: Int = 0,
    val uploadSpeedKbps: Int = 0,
    val bufferPercentage: Int = 0,
    val isLive: Boolean = true,
    val peersCount: Int = 0,
    val liveDelaySeconds: Int = 0,
    /** Engine status string (e.g. "prebuf", "dl"); empty until the first poll succeeds. */
    val status: String = "",
    val downloadedBytes: Long = 0,
    val bitrateBps: Long = 0
)

@Serializable
data class StreamInfo(
    val playbackUrl: String,
    val statUrl: String? = null,
    /** Outpace control endpoint (timeshift_status / timeshift_seek / timeshift_live). */
    val commandUrl: String? = null
)

@Serializable
data class StreamItem(
    val id: String,
    val name: String,
    val isFavorite: Boolean = false,
    val lastPlayed: Long? = null,
    val group: String = "",
    val logo: String = "",
    /** True once this link has connected and rendered video at least once. */
    val verified: Boolean = false,
    /** Times this link failed to load since it last worked. */
    val failures: Int = 0,
    /** Channel this link belongs to (several links can share one channel). Blank: the link's own name. */
    val channel: String = "",
    /** Download speed (kbps) seen the last time the link was checked; used to pick the best link of a channel. */
    val speed: Int = 0
)

@Serializable
data class UserSettings(
    val bufferTimeSeconds: Int = 5,
    val maxDownloadSpeedKbps: Int = 0,
    val maxUploadSpeedKbps: Int = 0,
    val autoPlayOnSelect: Boolean = true,
    val hardwareAcceleration: Boolean = true
)