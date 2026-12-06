package com.frange.kmpacestream.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.frange.kmpacestream.shared.domain.core.Result
import com.frange.kmpacestream.shared.domain.model.AceStreamStats
import com.frange.kmpacestream.shared.domain.repository.AceStreamRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.net.URL

class MainViewModel(
    private val aceStreamRepository: AceStreamRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<MainUiState>(MainUiState.Idle)
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _stats = MutableStateFlow(AceStreamStats())
    val stats: StateFlow<AceStreamStats> = _stats.asStateFlow()

    private val _timeshift = MutableStateFlow(TimeshiftUiState())
    val timeshift: StateFlow<TimeshiftUiState> = _timeshift.asStateFlow()

    private val _engineUp = MutableStateFlow(true)
    /** Whether the local engine answered its health check when the current stream was requested. */
    val engineUp: StateFlow<Boolean> = _engineUp.asStateFlow()

    /** The second channel shown next to the main one (no rewind or stats, just video). */
    data class SecondaryState(val id: String, val url: String? = null, val loading: Boolean = true, val error: Boolean = false)

    private val _secondary = MutableStateFlow<SecondaryState?>(null)
    val secondary: StateFlow<SecondaryState?> = _secondary.asStateFlow()
    private var secondaryClient: TimeshiftClient? = null

    fun playSecondary(contentId: String) {
        if (contentId.isBlank()) return
        stopSecondary()
        _secondary.value = SecondaryState(contentId)
        viewModelScope.launch {
            val result = aceStreamRepository.getStreamUrl(contentId.trim())
            // Ignore the answer if the user closed or replaced the second channel meanwhile
            if (_secondary.value?.id != contentId || _secondary.value?.loading != true) return@launch
            when (result) {
                is Result.Success -> {
                    secondaryClient = result.data.commandUrl?.let { TimeshiftClient(it) }
                    _secondary.value = SecondaryState(contentId, result.data.playbackUrl, loading = false)
                }
                is Result.Error -> _secondary.value = SecondaryState(contentId, null, loading = false, error = true)
            }
        }
    }

    fun stopSecondary() {
        val old = secondaryClient
        secondaryClient = null
        if (old != null) viewModelScope.launch(Dispatchers.IO) { old.stop() }
        _secondary.value = null
    }

    private var client: TimeshiftClient? = null
    private var pollJob: Job? = null
    private var generation = 0L

    // Replay bookkeeping: position = replayBaseMs + wall-clock elapsed since the replay started.
    private var replayBaseMs = 0L
    private var replayWallStart = 0L
    private var replayEndMs = 0L

    fun playContent(contentId: String) {
        if (contentId.isBlank()) return
        stopSession()

        viewModelScope.launch {
            _uiState.value = MainUiState.Loading
            _engineUp.value = engineHealthy()
            // The engine may be (re)starting: give it a few seconds before asking for the stream
            var waited = 0
            while (!_engineUp.value && waited < 12_000) {
                delay(500)
                waited += 500
                _engineUp.value = engineHealthy()
            }
            when (val result = aceStreamRepository.getStreamUrl(contentId.trim())) {
                is Result.Success -> {
                    val info = result.data
                    generation = 0
                    client = info.commandUrl?.let { TimeshiftClient(it) }
                    _timeshift.value = TimeshiftUiState(supported = client != null)
                    _uiState.value = MainUiState.Playing(info.playbackUrl, info.statUrl, info.commandUrl)
                    startPolling(info.statUrl)
                }
                is Result.Error -> _uiState.value = MainUiState.Error(result.error)
            }
        }
    }

    private suspend fun engineHealthy(): Boolean = withContext(Dispatchers.IO) {
        try {
            val c = URL("http://127.0.0.1:6878/healthz").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 800
            c.readTimeout = 800
            val ok = c.responseCode == 200
            c.disconnect()
            ok
        } catch (_: Exception) {
            false
        }
    }

    fun stopPlayback() {
        stopSession()
        _uiState.value = MainUiState.Idle
    }

    private fun stopSession() {
        pollJob?.cancel()
        pollJob = null
        val old = client
        client = null
        if (old != null) viewModelScope.launch(Dispatchers.IO) { old.stop() }
        _stats.value = AceStreamStats()
        _timeshift.value = TimeshiftUiState()
    }

    /** Jump to an absolute position on the retained timeline (ms). */
    fun seekTo(positionMs: Long) {
        val c = client ?: return
        val ts = _timeshift.value
        if (ts.busy) return
        if (positionMs >= ts.endMs - 3_000) {
            goLive()
            return
        }
        val target = positionMs.coerceIn(ts.startMs, ts.endMs)
        viewModelScope.launch {
            _timeshift.value = _timeshift.value.copy(busy = true, message = null)
            val v = withContext(Dispatchers.IO) { c.seek(target, generation) }
            if (v == null) {
                _timeshift.value = _timeshift.value.copy(busy = false, message = t("seek_fail"))
                return@launch
            }
            generation = v.generation
            replayBaseMs = v.snapshotStartMs ?: target
            replayEndMs = v.snapshotEndMs ?: _timeshift.value.endMs
            replayWallStart = nowMs()
            _timeshift.value = _timeshift.value.copy(isLive = false, positionMs = replayBaseMs, busy = false)
            val cur = _uiState.value as? MainUiState.Playing ?: return@launch
            _uiState.value = cur.copy(streamUrl = v.playbackUrl)
        }
    }

    fun skipBy(deltaMs: Long) {
        val ts = _timeshift.value
        if (!ts.canSeek) return
        seekTo((if (ts.isLive) ts.endMs else ts.positionMs) + deltaMs)
    }

    fun goLive() {
        val c = client ?: return
        if (_timeshift.value.busy || _timeshift.value.isLive) return
        viewModelScope.launch {
            _timeshift.value = _timeshift.value.copy(busy = true, message = null)
            val v = withContext(Dispatchers.IO) { c.live(generation) }
            if (v == null) {
                _timeshift.value = _timeshift.value.copy(busy = false, message = t("live_fail"))
                return@launch
            }
            generation = v.generation
            _timeshift.value = _timeshift.value.copy(isLive = true, busy = false, positionMs = _timeshift.value.endMs)
            val cur = _uiState.value as? MainUiState.Playing ?: return@launch
            _uiState.value = cur.copy(streamUrl = v.playbackUrl)
        }
    }

    private fun startPolling(statUrl: String?) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                if (statUrl != null) withContext(Dispatchers.IO) { pollStats(statUrl) }
                client?.let { c -> withContext(Dispatchers.IO) { pollTimeshift(c) } }
                delay(1000)
            }
        }
    }

    private fun pollStats(statUrl: String) {
        try {
            val conn = URL(statUrl).openConnection()
            conn.connectTimeout = 1000
            conn.readTimeout = 1000
            val text = conn.getInputStream().bufferedReader().use { it.readText() }
            val r = Json.parseToJsonElement(text).jsonObject["response"] as? JsonObject ?: return
            fun num(k: String) = (r[k] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            _stats.value = AceStreamStats(
                downloadSpeedKbps = num("speed_down").toInt(),
                uploadSpeedKbps = num("speed_up").toInt(),
                peersCount = (r["peers"] as? JsonPrimitive)?.intOrNull ?: 0,
                isLive = _timeshift.value.isLive,
                status = (r["status"] as? JsonPrimitive)?.content.orEmpty(),
                downloadedBytes = num("downloaded").toLong(),
                bitrateBps = ((r["metadata"] as? JsonObject)?.get("bitrate") as? JsonPrimitive)?.doubleOrNull?.toLong() ?: 0L
            )
        } catch (_: Exception) {
        }
    }

    private suspend fun pollTimeshift(c: TimeshiftClient) {
        val s = c.status() ?: return
        val prev = _timeshift.value
        val start = s.startMs ?: prev.startMs
        val end = s.endMs ?: prev.endMs
        if (prev.isLive) {
            _timeshift.value = prev.copy(startMs = start, endMs = end, positionMs = end)
        } else {
            val pos = replayBaseMs + (nowMs() - replayWallStart)
            if (pos >= replayEndMs - 500) {
                _timeshift.value = prev.copy(startMs = start, endMs = end, positionMs = replayEndMs)
                goLive()
            } else {
                _timeshift.value = prev.copy(startMs = start, endMs = end, positionMs = pos)
            }
        }
    }

    private fun nowMs(): Long = System.currentTimeMillis()

    override fun onCleared() {
        client?.let { c -> Thread { c.stop() }.start() }
        secondaryClient?.let { c -> Thread { c.stop() }.start() }
        super.onCleared()
    }
}
