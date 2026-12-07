package com.frange.zigurat.shared.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EngineResponseDto(
    @SerialName("response") val response: EnginePlaybackDataDto? = null,
    @SerialName("error") val error: String? = null
)

@Serializable
data class EnginePlaybackDataDto(
    @SerialName("playback_url") val playbackUrl: String,
    @SerialName("stat_url") val statUrl: String? = null,
    @SerialName("command_url") val commandUrl: String? = null
)