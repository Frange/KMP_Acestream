package com.frange.zigurat.shared.data.remote

import com.frange.zigurat.shared.data.remote.dto.EngineResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

class EngineApiClient(private val client: HttpClient) {
    private val baseUrl = "http://127.0.0.1:6878"

    suspend fun getStream(contentId: String): EngineResponseDto {
        return client.get("$baseUrl/ace/getstream") {
            parameter("id", contentId)
            parameter("format", "json")
        }.body()
    }

    /** HLS session (supports Outpace timeshift through the returned command_url). */
    suspend fun getManifest(contentId: String): EngineResponseDto {
        return client.get("$baseUrl/ace/manifest.m3u8") {
            parameter("id", contentId)
            parameter("format", "json")
        }.body()
    }
}