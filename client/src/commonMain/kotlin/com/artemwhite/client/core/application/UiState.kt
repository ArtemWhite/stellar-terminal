package com.artemwhite.client.core.application

/**
 * Единое состояние экрана: явные ветки Loading / Success / Error / Empty.
 * Пустой список — это Empty (а не Success(пусто)), чтобы UI мог показать
 * отдельную заглушку «ничего не найдено».
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
    data object Empty : UiState<Nothing>
}

/** Состояние операции, изменяющей данные (защита от double-submit). */
sealed interface SubmitState {
    data object Idle : SubmitState
    data object Submitting : SubmitState
    data class Done(val message: String? = null) : SubmitState
    data class Failed(val message: String) : SubmitState
}
