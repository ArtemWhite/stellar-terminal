package com.artemwhite.client.adapters.driven.satellite

import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.mapSuccess
import com.artemwhite.client.core.application.port.SatelliteGateway
import com.artemwhite.client.core.domain.model.PassPrediction
import com.artemwhite.client.core.domain.model.Position

/** HTTP-адаптер орбитальных данных (driven-сторона): запросы к satellite-service + ACL. */
class SatelliteHttpAdapter(private val api: ApiClient, private val baseUrl: String) : SatelliteGateway {
    override suspend fun position(objectId: String): ApiResult<Position> =
        api.get<PositionDto>("$baseUrl/api/v1/satellites/$objectId/position")
            .mapSuccess { it.toDomain() }

    override suspend fun passes(objectId: String): ApiResult<List<PassPrediction>> =
        api.get<List<PassPredictionDto>>("$baseUrl/api/v1/satellites/$objectId/passes")
            .mapSuccess { list -> list.map { it.toDomain() } }
}
