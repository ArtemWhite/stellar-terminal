package com.artemwhite.client.adapters.driving.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.usecase.AuthenticateUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(private val authenticate: AuthenticateUseCase) : ViewModel() {
    private val _submitState = MutableStateFlow<SubmitState>(SubmitState.Idle)
    val submitState: StateFlow<SubmitState> = _submitState.asStateFlow()

    fun login(email: String, password: String) {
        if (_submitState.value is SubmitState.Submitting) return
        _submitState.value = SubmitState.Submitting
        viewModelScope.launch {
            _submitState.value = when (val r = authenticate.login(email, password)) {
                is ApiResult.Success -> SubmitState.Done()
                is ApiResult.Failure -> SubmitState.Failed(r.message)
            }
        }
    }

    fun register(nickname: String, email: String, password: String) {
        if (_submitState.value is SubmitState.Submitting) return
        _submitState.value = SubmitState.Submitting
        viewModelScope.launch {
            _submitState.value = when (val r = authenticate.register(nickname, email, password)) {
                is ApiResult.Success -> SubmitState.Done()
                is ApiResult.Failure -> SubmitState.Failed(r.message)
            }
        }
    }
}
