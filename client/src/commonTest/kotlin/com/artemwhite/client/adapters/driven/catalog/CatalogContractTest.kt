package com.artemwhite.client.adapters.driven.catalog
import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.core.application.ApiResult

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.testutil.respondJson
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Контрактный тест адаптера каталога: фиксирует «проводной» формат (JSON-ключи и
 * enum-значения по `name`), который присылает catalog-service, независимо от
 * сериализатора. Если backend изменит контракт — тест упадёт.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogContractTest {

    @Test
    fun catalogPageWireFormatMapsToDomain() = runTest {
        val json = """
            {
              "items": [
                {
                  "id": "25544",
                  "name": "ISS (ZARYA)",
                  "category": "SATELLITE",
                  "subcategory": "STATION",
                  "description": "Международная космическая станция",
                  "sourceId": "celestrak-25544",
                  "sourceType": "CELESTRAK",
                  "status": "ACTIVE",
                  "createdAt": "2024-01-01T00:00:00Z",
                  "updatedAt": "2024-01-02T00:00:00Z",
                  "orbitalElements": {
                    "semiMajorAxisAu": 6793.0,
                    "eccentricity": 0.0005,
                    "inclinationDeg": 51.64,
                    "nodeDeg": 10.0,
                    "argumentOfPeriapsisDeg": 20.0,
                    "meanAnomalyDeg": 30.0,
                    "periodDays": 0.0645
                  }
                }
              ],
              "page": 0,
              "size": 200,
              "total": 1
            }
        """.trimIndent()
        val engine = MockEngine { respondJson(json) }
        val repository = CatalogHttpAdapter(ApiClient(engine), "http://localhost:8081")

        val result = repository.search(ObjectCategory.SATELLITE, ObjectStatus.ACTIVE, "ISS", 0, 200)

        val page = assertIs<ApiResult.Success<Page<SpaceObject>>>(result).data
        assertEquals(0, page.page)
        assertEquals(200, page.size)
        assertEquals(1L, page.total)
        val obj = page.items.single()
        assertEquals("25544", obj.id)
        assertEquals("ISS (ZARYA)", obj.name)
        assertEquals(ObjectCategory.SATELLITE, obj.category)
        assertEquals(SatelliteSubcategory.STATION, obj.subcategory)
        assertEquals("celestrak-25544", obj.sourceId)
        assertEquals(SourceType.CELESTRAK, obj.sourceType)
        assertEquals(0.0645, obj.orbitalElements!!.periodDays!!, 1e-9)
    }
}
