package com.frange.kmpacestream.platform

import android.content.Context
import android.util.Log
import com.frange.kmpacestream.shared.domain.model.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class AceStreamAndroidController(private val context: Context) {

    companion object {
        private const val TAG = "AceStreamController"
        private const val DEFAULT_PORT = 6878 // Puerto HTTP estándar del motor de Ace Stream
        private const val SID = "kmp-client"
        private const val PRODUCT_KEY = "kmp-client"
    }

    /**
     * Despierta el motor de Ace Stream en segundo plano mediante un Foreground Service
     * y solicita la sesión de reproducción por HTTP local.
     */
    suspend fun startSession(contentId: String): Result<StreamInfo> {
        val cleanId = extractContentId(contentId)
        if (cleanId.isBlank()) {
            return Result.failure(Exception("Content ID vacío"))
        }

        return withContext(Dispatchers.IO) {
            try {
                // 1. Start the bundled Outpace engine and wait until its HTTP API answers
                OutpaceEngineService.start(context)
                if (!waitForEngine()) {
                    return@withContext Result.failure(Exception("Engine did not start (refused)"))
                }

                // 2. Consultamos la API HTTP local del motor
                val encodedContentId = URLEncoder.encode(cleanId, "UTF-8")
                // HLS session: enables rewind (timeshift) through the returned command_url
                val requestUrl = "http://127.0.0.1:$DEFAULT_PORT/ace/manifest.m3u8" +
                        "?sid=$SID" +
                        "&product_key=$PRODUCT_KEY" +
                        "&format=json" +
                        "&id=$encodedContentId"

                Log.d(TAG, "Start session: $requestUrl")

                val connection = URL(requestUrl).openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 30_000
                connection.readTimeout = 60_000
                connection.instanceFollowRedirects = true

                val responseCode = connection.responseCode
                val inputStream = if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val responseBody = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
                connection.disconnect()

                Log.d(TAG, "AceStream response: $responseBody")

                if (responseCode !in 200..299) {
                    return@withContext Result.failure(
                        Exception("AceStream HTTP $responseCode: $responseBody")
                    )
                }

                val json = JSONObject(responseBody)
                val error = if (json.has("error") && !json.isNull("error")) {
                    json.optString("error")
                } else {
                    null
                }

                if (!error.isNullOrBlank()) {
                    return@withContext Result.failure(Exception("AceStream error: $error"))
                }

                val response = json.optJSONObject("response") ?: return@withContext Result.failure(
                    Exception("AceStream no devolvió response")
                )

                val playbackUrl = response.optString("playback_url", "")
                if (playbackUrl.isBlank()) {
                    return@withContext Result.failure(Exception("AceStream no devolvió playback_url"))
                }

                Log.d(TAG, "Playback URL: $playbackUrl")
                Result.success(
                    StreamInfo(
                        playbackUrl = playbackUrl,
                        statUrl = response.optString("stat_url", "").ifBlank { null },
                        commandUrl = response.optString("command_url", "").ifBlank { null }
                    )
                )

            } catch (e: Exception) {
                Log.e(TAG, "Error startSession", e)
                Result.failure(e)
            }
        }
    }

    private suspend fun waitForEngine(timeoutMs: Long = 15_000): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            try {
                val c = URL("http://127.0.0.1:$DEFAULT_PORT/healthz").openConnection() as HttpURLConnection
                c.connectTimeout = 1000
                c.readTimeout = 1000
                val ok = c.responseCode == 200
                c.disconnect()
                if (ok) return true
            } catch (_: Exception) {
            }
            kotlinx.coroutines.delay(300)
        }
        return false
    }

    fun extractContentId(value: String): String {
        val input = value.trim()
        if (input.startsWith("acestream://")) {
            return input
                .removePrefix("acestream://")
                .substringBefore("?")
                .substringBefore("/")
                .trim()
        }

        if (input.startsWith("acestream:") && input.contains("content_id=")) {
            return input
                .substringAfter("content_id=")
                .substringBefore("&")
                .trim()
        }

        return input
    }

}