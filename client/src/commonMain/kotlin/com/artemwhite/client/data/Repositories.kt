package com.artemwhite.client.data

import com.artemwhite.client.data.model.AddFavoriteRequest
import com.artemwhite.client.data.model.AuthResponse
import com.artemwhite.client.data.model.Favorite
import com.artemwhite.client.data.model.LoginRequest
import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.ObjectStatus
import com.artemwhite.client.data.model.Page
import com.artemwhite.client.data.model.PassPrediction
import com.artemwhite.client.data.model.Position
import com.artemwhite.client.data.model.RegisterRequest
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.data.model.User
import com.artemwhite.client.platform.TokenStorage
import io.ktor.client.request.parameter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Реактивный снимок сессии (для индикатора входа и кнопки выхода). */
data class SessionState(
    val token: String?,
    val user: User?,
) {
    val isLoggedIn: Boolean get() = token != null
}

/** Хранит текущую сессию (opaque-токен + пользователь) и персистит токен. */
class SessionManager(private val tokenStorage: TokenStorage) {
    private val _state = MutableStateFlow(SessionState(token = tokenStorage.load(), user = null))
    val state: StateFlow<SessionState> = _state.asStateFlow()

    val token: String? get() = _state.value.token
    val currentUser: User? get() = _state.value.user
    val isLoggedIn: Boolean get() = _state.value.isLoggedIn

    fun onLoggedIn(auth: AuthResponse) {
        _state.value = SessionState(token = auth.token, user = auth.user)
        tokenStorage.save(auth.token)
    }

    fun logout() {
        _state.value = SessionState(token = null, user = null)
        tokenStorage.clear()
    }
}

/** Каталог космических объектов (catalog-service). */
class CatalogRepository(private val api: ApiClient) {
    suspend fun search(
        category: ObjectCategory?,
        status: ObjectStatus?,
        query: String?,
        page: Int,
        size: Int,
    ): ApiResult<Page<SpaceObject>> =
        api.get("${ApiConfig.catalogBaseUrl}/api/v1/objects") {
            category?.let { parameter("category", it.name) }
            status?.let { parameter("status", it.name) }
            query?.takeIf { it.isNotBlank() }?.let { parameter("query", it) }
            parameter("page", page)
            parameter("size", size)
        }

    suspend fun get(id: String): ApiResult<SpaceObject> =
        api.get("${ApiConfig.catalogBaseUrl}/api/v1/objects/$id")
}

/** Орбитальные данные (satellite-service). */
class SatelliteRepository(private val api: ApiClient) {
    suspend fun position(objectId: String): ApiResult<Position> =
        api.get("${ApiConfig.satelliteBaseUrl}/api/v1/satellites/$objectId/position")

    suspend fun passes(objectId: String): ApiResult<List<PassPrediction>> =
        api.get("${ApiConfig.satelliteBaseUrl}/api/v1/satellites/$objectId/passes")
}

/** Регистрация и вход (user-service). */
class AuthRepository(
    private val api: ApiClient,
    private val session: SessionManager,
) {
    suspend fun login(email: String, password: String): ApiResult<User> {
        val result = api.post<AuthResponse, LoginRequest>(
            "${ApiConfig.userBaseUrl}/api/v1/auth/login",
            LoginRequest(email, password),
        )
        return when (result) {
            is ApiResult.Success -> {
                session.onLoggedIn(result.data)
                ApiResult.Success(result.data.user)
            }
            is ApiResult.Failure -> result
        }
    }

    suspend fun register(nickname: String, email: String, password: String): ApiResult<User> =
        api.post("${ApiConfig.userBaseUrl}/api/v1/auth/register", RegisterRequest(nickname, email, password))
}

/** Избранное (user-service). */
class FavoritesRepository(
    private val api: ApiClient,
    private val session: SessionManager,
) {
    suspend fun list(userId: String): ApiResult<Page<Favorite>> =
        api.get("${ApiConfig.userBaseUrl}/api/v1/users/$userId/favorites", session.token)

    suspend fun add(userId: String, objectId: String): ApiResult<Favorite> =
        api.post(
            "${ApiConfig.userBaseUrl}/api/v1/users/$userId/favorites",
            AddFavoriteRequest(objectId),
            session.token,
        )

    suspend fun remove(userId: String, objectId: String): ApiResult<Unit> =
        api.delete("${ApiConfig.userBaseUrl}/api/v1/users/$userId/favorites/$objectId", session.token)
}
