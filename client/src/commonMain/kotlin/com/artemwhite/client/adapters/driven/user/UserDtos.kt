package com.artemwhite.client.adapters.driven.user

import com.artemwhite.client.core.domain.model.AuthResponse
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.Role
import com.artemwhite.client.core.domain.model.User
import kotlinx.serialization.Serializable

/** Проводной DTO пользователя (user-service). */
@Serializable
data class UserDto(
    val id: String,
    val nickname: String,
    val email: String,
    val role: Role,
    val createdAt: String,
)

/** Проводной DTO результата входа (user-service). */
@Serializable
data class AuthResponseDto(
    val user: UserDto,
    val token: String,
)

/** Проводной DTO тела входа (user-service). */
@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
)

/** Проводной DTO тела регистрации (user-service). */
@Serializable
data class RegisterRequestDto(
    val nickname: String,
    val email: String,
    val password: String,
)

/** Проводной DTO избранного (user-service). */
@Serializable
data class FavoriteDto(
    val objectId: String,
    val name: String,
    val category: ObjectCategory,
    val addedAt: String,
)

/** Проводной DTO страницы избранного (user-service `PageResult<T>`). */
@Serializable
data class FavoritePageDto(
    val items: List<FavoriteDto>,
    val page: Int,
    val size: Int,
    val total: Long,
)

/** Проводной DTO добавления в избранное (user-service). */
@Serializable
data class AddFavoriteRequestDto(
    val objectId: String,
)

fun UserDto.toDomain(): User = User(id = id, nickname = nickname, email = email, role = role, createdAt = createdAt)

fun AuthResponseDto.toDomain(): AuthResponse = AuthResponse(user = user.toDomain(), token = token)

fun FavoriteDto.toDomain(): Favorite = Favorite(objectId = objectId, name = name, category = category, addedAt = addedAt)

fun FavoritePageDto.toDomain(): Page<Favorite> = Page(
    items = items.map { it.toDomain() },
    page = page,
    size = size,
    total = total,
)


fun User.toDto(): UserDto = UserDto(id = id, nickname = nickname, email = email, role = role, createdAt = createdAt)

fun AuthResponse.toDto(): AuthResponseDto = AuthResponseDto(user = user.toDto(), token = token)

fun Favorite.toDto(): FavoriteDto = FavoriteDto(objectId = objectId, name = name, category = category, addedAt = addedAt)
