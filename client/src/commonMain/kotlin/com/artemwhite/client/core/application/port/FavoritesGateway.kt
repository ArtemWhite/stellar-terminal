package com.artemwhite.client.core.application.port

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.domain.model.Page

/** Исходящий порт избранного (user-service). */
interface FavoritesGateway {
    suspend fun list(userId: String): ApiResult<Page<Favorite>>
    suspend fun add(userId: String, objectId: String): ApiResult<Favorite>
    suspend fun remove(userId: String, objectId: String): ApiResult<Unit>
}
