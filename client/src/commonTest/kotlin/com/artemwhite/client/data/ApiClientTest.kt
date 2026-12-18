package com.artemwhite.client.data

import com.artemwhite.client.core.ProblemDetail
import com.artemwhite.client.data.model.AuthResponse
import com.artemwhite.client.data.model.LoginRequest
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.testutil.respondJson
import com.artemwhite.client.testutil.sampleAuthResponse
import com.artemwhite.client.testutil.sampleSpaceObject
import com.artemwhite.client.testutil.testJson
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ApiClientTest {

    @Test
    fun getSuccessReturnsParsedBody() = runTest {
        val obj = sampleSpaceObject()
        val engine = MockEngine { respondJson(testJson.encodeToString(obj)) }
        val result = ApiClient(engine).get<SpaceObject>("http://catalog/api/v1/objects/1")
        assertEquals(obj, assertIs<ApiResult.Success<SpaceObject>>(result).data)
    }

    @Test
    fun postSuccessReturnsParsedBody() = runTest {
        val auth = sampleAuthResponse()
        val engine = MockEngine { respondJson(testJson.encodeToString(auth)) }
        val result = ApiClient(engine).post<AuthResponse, LoginRequest>(
            "http://user/api/v1/auth/login",
            LoginRequest(email = "neo@example.com", password = "secret"),
        )
        assertEquals(auth, assertIs<ApiResult.Success<AuthResponse>>(result).data)
    }

    @Test
    fun errorStatusWithProblemDetailParsesDetail() = runTest {
        val detail = ProblemDetail(type = "about:blank", title = "Unauthorized", status = 401, detail = "Неверный логин или пароль")
        val engine = MockEngine { respondJson(testJson.encodeToString(detail), HttpStatusCode.Unauthorized) }
        val result = ApiClient(engine).get<SpaceObject>("http://catalog/api/v1/objects/1")
        val failure = assertIs<ApiResult.Failure>(result)
        assertEquals("Неверный логин или пароль", failure.message)
        assertEquals(401, failure.statusCode)
    }

    @Test
    fun errorStatusWithoutProblemDetailFallsBackToStatusMessage() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.NotFound) }
        val result = ApiClient(engine).get<SpaceObject>("http://catalog/api/v1/objects/1")
        val failure = assertIs<ApiResult.Failure>(result)
        assertEquals("Объект не найден", failure.message)
        assertEquals(404, failure.statusCode)
    }

    @Test
    fun thrownIOExceptionBecomesFriendlyFailure() = runTest {
        val engine = MockEngine { throw IOException("connection refused") }
        val result = ApiClient(engine).get<SpaceObject>("http://catalog/api/v1/objects/1")
        val failure = assertIs<ApiResult.Failure>(result)
        assertEquals("Нет соединения с сервером. Проверьте, что backend запущен", failure.message)
        assertNull(failure.statusCode)
    }

    @Test
    fun authHeaderAttachedWhenTokenPassed() = runTest {
        val obj = sampleSpaceObject()
        val engine = MockEngine { request ->
            assertEquals("Bearer secret-token", request.headers[HttpHeaders.Authorization])
            respondJson(testJson.encodeToString(obj))
        }
        ApiClient(engine).get<SpaceObject>("http://catalog/api/v1/objects/1", token = "secret-token")
    }

    @Test
    fun authHeaderAbsentWithoutToken() = runTest {
        val obj = sampleSpaceObject()
        val engine = MockEngine { request ->
            assertNull(request.headers[HttpHeaders.Authorization])
            respondJson(testJson.encodeToString(obj))
        }
        ApiClient(engine).get<SpaceObject>("http://catalog/api/v1/objects/1")
    }

    @Test
    fun deleteReturnsUnitOn2xxAndFailureOnError() = runTest {
        val ok = ApiClient(MockEngine { respond("", HttpStatusCode.NoContent) }).delete("http://user/api/v1/favorites/1")
        assertEquals(ApiResult.Success(Unit), ok)

        val error = ApiClient(MockEngine { respond("", HttpStatusCode.NotFound) }).delete("http://user/api/v1/favorites/1")
        assertEquals(404, assertIs<ApiResult.Failure>(error).statusCode)
    }
}
