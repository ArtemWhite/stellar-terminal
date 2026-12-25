package com.artemwhite.client.core.application.port

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.SpaceObject

/** Исходящий порт каталога космических объектов (catalog-service). */
interface CatalogGateway {
    suspend fun search(
        category: ObjectCategory?,
        status: ObjectStatus?,
        query: String?,
        page: Int,
        size: Int,
    ): ApiResult<Page<SpaceObject>>

    suspend fun get(id: String): ApiResult<SpaceObject>
}
