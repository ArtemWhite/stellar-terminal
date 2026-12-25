package com.artemwhite.client.core.application.port

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.domain.model.AuthResponse
import com.artemwhite.client.core.domain.model.User

/** Исходящий порт регистрации и входа (user-service). */
interface AuthGateway {
    suspend fun login(email: String, password: String): ApiResult<AuthResponse>
    suspend fun register(nickname: String, email: String, password: String): ApiResult<User>
}
