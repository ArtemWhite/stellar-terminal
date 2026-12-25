package com.artemwhite.client.core.application

/** Результат сетевого вызова: успех с данными либо человекочитаемая ошибка. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val message: String, val statusCode: Int? = null) : ApiResult<Nothing>
}

/** Преобразует результат сети в состояние экрана ([UiState]). */
fun <T> ApiResult<T>.toUiState(): UiState<T> = when (this) {
    is ApiResult.Success -> UiState.Success(data)
    is ApiResult.Failure -> UiState.Error(message)
}

/** Применяет [transform] к значению успеха, пробрасывая ошибку без изменений. */
fun <T, R> ApiResult<T>.mapSuccess(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Failure -> this
}
