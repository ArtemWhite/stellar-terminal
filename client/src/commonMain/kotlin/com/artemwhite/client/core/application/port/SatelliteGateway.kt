package com.artemwhite.client.core.application.port

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.domain.model.PassPrediction
import com.artemwhite.client.core.domain.model.Position

/** Исходящий порт орбитальных данных (satellite-service). */
interface SatelliteGateway {
    suspend fun position(objectId: String): ApiResult<Position>
    suspend fun passes(objectId: String): ApiResult<List<PassPrediction>>
}
