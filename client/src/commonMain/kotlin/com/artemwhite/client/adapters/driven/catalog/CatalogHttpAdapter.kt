package com.artemwhite.client.adapters.driven.catalog

import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.mapSuccess
import com.artemwhite.client.core.application.port.CatalogGateway
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.SpaceObject
import io.ktor.client.request.parameter

/** HTTP-адаптер каталога (driven-сторона): запросы к catalog-service + ACL-маппинг DTO → домен. */
class CatalogHttpAdapter(private val api: ApiClient, private val baseUrl: String) : CatalogGateway {
    override suspend fun search(
        category: ObjectCategory?,
        status: ObjectStatus?,
        query: String?,
        page: Int,
        size: Int,
    ): ApiResult<Page<SpaceObject>> =
        api.get<CatalogPageDto>("$baseUrl/api/v1/objects") {
            category?.let { parameter("category", it.name) }
            status?.let { parameter("status", it.name) }
            query?.takeIf { it.isNotBlank() }?.let { parameter("query", it) }
            parameter("page", page)
            parameter("size", size)
        }.mapSuccess { it.toDomain() }

    override suspend fun get(id: String): ApiResult<SpaceObject> =
        api.get<CatalogObjectDto>("$baseUrl/api/v1/objects/$id").mapSuccess { it.toDomain() }
}
