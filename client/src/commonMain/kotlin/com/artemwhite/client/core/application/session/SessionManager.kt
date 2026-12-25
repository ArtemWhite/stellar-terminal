package com.artemwhite.client.core.application.session

import com.artemwhite.client.core.application.port.TokenStorage
import com.artemwhite.client.core.domain.model.AuthResponse
import com.artemwhite.client.core.domain.model.User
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
