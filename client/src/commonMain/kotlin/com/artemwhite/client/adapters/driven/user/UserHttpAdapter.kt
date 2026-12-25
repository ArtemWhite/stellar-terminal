package com.artemwhite.client.adapters.driven.user

import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.mapSuccess
import com.artemwhite.client.core.application.port.AuthGateway
import com.artemwhite.client.core.application.port.FavoritesGateway
import com.artemwhite.client.core.application.port.SettingsGateway
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.application.settings.DisplaySettingsPayload
import com.artemwhite.client.core.application.settings.toPayload
import com.artemwhite.client.core.application.settings.toSettings
import com.artemwhite.client.core.domain.model.AuthResponse
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.User
import com.artemwhite.client.core.domain.settings.MapSettings

/** HTTP-адаптер user-service (driven-сторона): вход, регистрация, избранное, настройки + ACL. */
class UserHttpAdapter(
    private val api: ApiClient,
    private val session: SessionManager,
    private val baseUrl: String,
) : AuthGateway, FavoritesGateway, SettingsGateway {
    override suspend fun login(email: String, password: String): ApiResult<AuthResponse> =
        api.post<AuthResponseDto, LoginRequestDto>(
            "$baseUrl/api/v1/auth/login",
            LoginRequestDto(email, password),
        ).mapSuccess { it.toDomain() }

    override suspend fun register(nickname: String, email: String, password: String): ApiResult<User> =
        api.post<UserDto, RegisterRequestDto>(
            "$baseUrl/api/v1/auth/register",
            RegisterRequestDto(nickname, email, password),
        ).mapSuccess { it.toDomain() }

    override suspend fun list(userId: String): ApiResult<Page<Favorite>> =
        api.get<FavoritePageDto>("$baseUrl/api/v1/users/$userId/favorites", session.token)
            .mapSuccess { it.toDomain() }

    override suspend fun add(userId: String, objectId: String): ApiResult<Favorite> =
        api.post<FavoriteDto, AddFavoriteRequestDto>(
            "$baseUrl/api/v1/users/$userId/favorites",
            AddFavoriteRequestDto(objectId),
            session.token,
        ).mapSuccess { it.toDomain() }

    override suspend fun remove(userId: String, objectId: String): ApiResult<Unit> =
        api.delete("$baseUrl/api/v1/users/$userId/favorites/$objectId", session.token)

    override suspend fun get(userId: String): ApiResult<MapSettings> =
        api.get<DisplaySettingsPayload>("$baseUrl/api/v1/users/$userId/settings")
            .mapSuccess { it.toSettings() }

    override suspend fun put(userId: String, settings: MapSettings): ApiResult<MapSettings> =
        api.put<DisplaySettingsPayload, DisplaySettingsPayload>(
            "$baseUrl/api/v1/users/$userId/settings",
            settings.toPayload(),
        ).mapSuccess { it.toSettings() }
}
