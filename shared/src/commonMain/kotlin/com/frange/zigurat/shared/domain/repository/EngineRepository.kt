package com.frange.zigurat.shared.domain.repository

import com.frange.zigurat.shared.domain.core.NetworkError
import com.frange.zigurat.shared.domain.core.Result
import com.frange.zigurat.shared.domain.model.StreamInfo

interface EngineRepository {
    suspend fun getStreamUrl(contentId: String): Result<StreamInfo, NetworkError>
}