package com.artemwhite.client.data

import com.artemwhite.client.core.UiState

/** Преобразует результат сети в состояние экрана ([UiState]). */
fun <T> ApiResult<T>.toUiState(): UiState<T> = when (this) {
    is ApiResult.Success -> UiState.Success(data)
    is ApiResult.Failure -> UiState.Error(message)
}
