package com.artemwhite.client.adapters.driven.satellite
import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.core.application.ApiResult

import com.artemwhite.client.core.domain.model.PassPrediction
import com.artemwhite.client.core.domain.model.Position
import com.artemwhite.client.testutil.respondJson
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Контрактные тесты адаптера орбитальных данных (satellite-service): фиксируют
 * «проводной» JSON-формат позиции и пролётов.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SatelliteContractTest {

    @Test
    fun positionWireFormatMapsToDomain() = runTest {
        val json = """{"x":1.0,"y":2.0,"z":3.0,"vx":0.1,"vy":0.2,"vz":0.3}"""
        val engine = MockEngine { respondJson(json) }
        val repository = SatelliteHttpAdapter(ApiClient(engine), "http://localhost:8085")

        val result = repository.position("25544")

        val position = assertIs<ApiResult.Success<Position>>(result).data
        assertEquals(1.0, position.x, 1e-9)
        assertEquals(2.0, position.y, 1e-9)
        assertEquals(3.0, position.z, 1e-9)
        assertEquals(0.1, position.vx, 1e-9)
        assertEquals(0.2, position.vy, 1e-9)
        assertEquals(0.3, position.vz, 1e-9)
    }

    @Test
    fun passesWireFormatMapsToDomain() = runTest {
        val json = """[{"objectId":"25544","start":"2024-06-01T00:00:00Z","end":"2024-06-01T00:10:00Z","maxElevation":45.0}]"""
        val engine = MockEngine { respondJson(json) }
        val repository = SatelliteHttpAdapter(ApiClient(engine), "http://localhost:8085")

        val result = repository.passes("25544")

        val passes = assertIs<ApiResult.Success<List<PassPrediction>>>(result).data
        assertEquals(1, passes.size)
        val pass = passes.single()
        assertEquals("25544", pass.objectId)
        assertEquals("2024-06-01T00:00:00Z", pass.start)
        assertEquals("2024-06-01T00:10:00Z", pass.end)
        assertEquals(45.0, pass.maxElevation, 1e-9)
    }
}
