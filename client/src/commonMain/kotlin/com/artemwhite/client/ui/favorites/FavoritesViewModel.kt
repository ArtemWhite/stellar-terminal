package com.artemwhite.client.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.SubmitState
import com.artemwhite.client.core.UiState
import com.artemwhite.client.data.ApiResult
import com.artemwhite.client.data.FavoritesRepository
import com.artemwhite.client.data.SessionManager
import com.artemwhite.client.data.model.Favorite
import com.artemwhite.client.data.toUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FavoritesViewModel(
    private val favoritesRepository: FavoritesRepository,
    private val session: SessionManager,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<Favorite>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Favorite>>> = _state.asStateFlow()

    private val _removeAction = MutableStateFlow<SubmitState>(SubmitState.Idle)
    val removeAction: StateFlow<SubmitState> = _removeAction.asStateFlow()

    val isLoggedIn: Boolean get() = session.isLoggedIn

    init {
        refresh()
    }

    fun refresh() {
        val userId = session.currentUser?.id
        if (userId == null) {
            _state.value = UiState.Error("Войдите в аккаунт, чтобы видеть избранное")
            return
        }
        viewModelScope.launch {
            _state.value = UiState.Loading
            _state.value = when (val r = favoritesRepository.list(userId)) {
                is ApiResult.Success ->
                    if (r.data.items.isEmpty()) UiState.Empty else UiState.Success(r.data.items)
                is ApiResult.Failure -> UiState.Error(r.message)
            }
        }
    }

    fun remove(objectId: String) {
        val userId = session.currentUser?.id ?: return
        if (_removeAction.value is SubmitState.Submitting) return
        _removeAction.value = SubmitState.Submitting
        viewModelScope.launch {
            when (val r = favoritesRepository.remove(userId, objectId)) {
                is ApiResult.Success -> {
                    _removeAction.value = SubmitState.Idle
                    refresh()
                }
                is ApiResult.Failure -> _removeAction.value = SubmitState.Failed(r.message)
            }
        }
    }
}
