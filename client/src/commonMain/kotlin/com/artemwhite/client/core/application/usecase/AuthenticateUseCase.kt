package com.artemwhite.client.core.application.usecase

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.port.AuthGateway
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.domain.model.User

/**
 * Сценарий входа и регистрации: единственная точка, где вход устанавливает сессию,
 * а регистрация после успеха сразу входит (opaque-токен выдаётся только при login).
 */
class AuthenticateUseCase(
    private val authGateway: AuthGateway,
    private val session: SessionManager,
) {
    suspend fun login(email: String, password: String): ApiResult<User> =
        when (val result = authGateway.login(email, password)) {
            is ApiResult.Success -> {
                session.onLoggedIn(result.data)
                ApiResult.Success(result.data.user)
            }
            is ApiResult.Failure -> result
        }

    suspend fun register(nickname: String, email: String, password: String): ApiResult<User> =
        when (val registered = authGateway.register(nickname, email, password)) {
            is ApiResult.Failure -> registered
            is ApiResult.Success -> when (val login = authGateway.login(email, password)) {
                is ApiResult.Success -> {
                    session.onLoggedIn(login.data)
                    ApiResult.Success(login.data.user)
                }
                is ApiResult.Failure -> login
            }
        }
}
