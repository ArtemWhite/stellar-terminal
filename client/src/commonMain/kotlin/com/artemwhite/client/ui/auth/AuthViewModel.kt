package com.artemwhite.client.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.SubmitState
import com.artemwhite.client.data.ApiResult
import com.artemwhite.client.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _submitState = MutableStateFlow<SubmitState>(SubmitState.Idle)
    val submitState: StateFlow<SubmitState> = _submitState.asStateFlow()

    fun login(email: String, password: String) {
        if (_submitState.value is SubmitState.Submitting) return
        _submitState.value = SubmitState.Submitting
        viewModelScope.launch {
            _submitState.value = when (val r = authRepository.login(email, password)) {
                is ApiResult.Success -> SubmitState.Done()
                is ApiResult.Failure -> SubmitState.Failed(r.message)
            }
        }
    }

    fun register(nickname: String, email: String, password: String) {
        if (_submitState.value is SubmitState.Submitting) return
        _submitState.value = SubmitState.Submitting
        viewModelScope.launch {
            when (val r = authRepository.register(nickname, email, password)) {
                is ApiResult.Failure -> _submitState.value = SubmitState.Failed(r.message)
                is ApiResult.Success -> {
                    // Регистрация не выдаёт токен — сразу входим, чтобы сессия стала активной.
                    _submitState.value = when (val login = authRepository.login(email, password)) {
                        is ApiResult.Success -> SubmitState.Done()
                        is ApiResult.Failure -> SubmitState.Failed(login.message)
                    }
                }
            }
        }
    }
}
