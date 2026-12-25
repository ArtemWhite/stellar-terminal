package com.artemwhite.client.adapters.driven.user

import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.domain.model.AuthResponse
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.Role
import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.respondJson
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Контрактные тесты адаптера user-service: фиксируют «проводной» JSON-формат
 * входа и избранного. Установка сессии — ответственность `AuthenticateUseCase`,
 * поэтому здесь проверяется только маппинг DTO → домен.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UserContractTest {

    @Test
    fun loginWireFormatMapsToDomain() = runTest {
        val json = """
            {
              "user": {
                "id": "u1",
                "nickname": "neo",
                "email": "neo@example.com",
                "role": "REGISTERED",
                "createdAt": "2024-01-01T00:00:00Z"
              },
              "token": "tok-123"
            }
        """.trimIndent()
        val engine = MockEngine { respondJson(json) }
        val session = SessionManager(FakeTokenStorage())
        val adapter = UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083")

        val result = adapter.login("neo@example.com", "secret")

        val auth = assertIs<ApiResult.Success<AuthResponse>>(result).data
        assertEquals("u1", auth.user.id)
        assertEquals("neo", auth.user.nickname)
        assertEquals(Role.REGISTERED, auth.user.role)
        assertEquals("tok-123", auth.token)
    }

    @Test
    fun favoritesPageWireFormatMapsToDomain() = runTest {
        val json = """
            {
              "items": [
                {"objectId": "25544", "name": "ISS", "category": "SATELLITE", "addedAt": "2024-06-01T00:00:00Z"}
              ],
              "page": 0,
              "size": 50,
              "total": 1
            }
        """.trimIndent()
        val engine = MockEngine { respondJson(json) }
        val session = SessionManager(FakeTokenStorage("tok"))
        val adapter = UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083")

        val result = adapter.list("u1")

        val page = assertIs<ApiResult.Success<Page<Favorite>>>(result).data
        assertEquals(1L, page.total)
        val fav = page.items.single()
        assertEquals("25544", fav.objectId)
        assertEquals("ISS", fav.name)
        assertEquals(ObjectCategory.SATELLITE, fav.category)
    }
}
