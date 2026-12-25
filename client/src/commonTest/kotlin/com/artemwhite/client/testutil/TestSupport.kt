package com.artemwhite.client.testutil

import com.artemwhite.client.core.domain.model.AuthResponse
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements
import com.artemwhite.client.core.domain.model.PassPrediction
import com.artemwhite.client.core.domain.model.Position
import com.artemwhite.client.core.domain.model.Role
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.model.User
import com.artemwhite.client.core.application.port.TokenStorage
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json

/** Json с теми же параметрами, что и в `ApiClient` (ignoreUnknownKeys, coerceInputValues, isLenient). */
val testJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
}

/** Фейковое хранилище токена без платформенных зависимостей. */
class FakeTokenStorage(private var stored: String? = null) : TokenStorage {
    var saveCalls: Int = 0
        private set
    var clearCalls: Int = 0
        private set

    override fun save(token: String) {
        stored = token
        saveCalls++
    }

    override fun load(): String? = stored

    override fun clear() {
        stored = null
        clearCalls++
    }
}

fun sampleSpaceObject(
    id: String = "1",
    name: String = "ISS",
    category: ObjectCategory = ObjectCategory.SATELLITE,
    subcategory: SatelliteSubcategory? = SatelliteSubcategory.SCIENTIFIC,
    description: String = "International Space Station",
    sourceId: String = "celestrak-25544",
    sourceType: SourceType = SourceType.CELESTRAK,
    status: ObjectStatus = ObjectStatus.ACTIVE,
    createdAt: String = "2024-01-01T00:00:00Z",
    updatedAt: String = "2024-01-02T00:00:00Z",
    orbitalElements: OrbitalElements? = null,
    parentObjectId: String? = null,
): SpaceObject =
    SpaceObject(
        id = id,
        name = name,
        category = category,
        subcategory = subcategory,
        description = description,
        sourceId = sourceId,
        sourceType = sourceType,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
        orbitalElements = orbitalElements,
        parentObjectId = parentObjectId,
    )

fun sampleUser(
    id: String = "u1",
    nickname: String = "neo",
    email: String = "neo@example.com",
    role: Role = Role.REGISTERED,
    createdAt: String = "2024-01-01T00:00:00Z",
): User = User(id, nickname, email, role, createdAt)

fun sampleAuthResponse(
    user: User = sampleUser(),
    token: String = "tok-123",
): AuthResponse = AuthResponse(user = user, token = token)

fun samplePosition(): Position = Position(x = 1.0, y = 2.0, z = 3.0, vx = 0.1, vy = 0.2, vz = 0.3)

fun samplePassPrediction(objectId: String = "1"): PassPrediction =
    PassPrediction(objectId = objectId, start = "2024-06-01T00:00:00Z", end = "2024-06-01T00:10:00Z", maxElevation = 45.0)

fun sampleFavorite(
    objectId: String = "1",
    name: String = "ISS",
    category: ObjectCategory = ObjectCategory.SATELLITE,
    addedAt: String = "2024-06-01T00:00:00Z",
): Favorite = Favorite(objectId = objectId, name = name, category = category, addedAt = addedAt)

/** Отвечает JSON-строкой с заголовком `Content-Type: application/json`. */
suspend fun MockRequestHandleScope.respondJson(
    content: String,
    status: HttpStatusCode = HttpStatusCode.OK,
) = respond(content = content, status = status, headers = headersOf(HttpHeaders.ContentType, "application/json"))

/**
 * [MockEngine] на заданном диспетчере. По умолчанию Ktor `MockEngine` выполняет
 * обработчики на IO-диспетчере, из-за чего `advanceUntilIdle()` в тестах на
 * `runTest` возвращается раньше, чем отработает ответ. Явная привязка к
 * тестовому диспетчеру делает ответ детерминированным.
 */
fun testMockEngine(
    dispatcher: CoroutineDispatcher,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
): HttpClientEngine = MockEngine.create {
    this.dispatcher = dispatcher
    addHandler(handler)
}
