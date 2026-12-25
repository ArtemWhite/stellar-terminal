package com.artemwhite.client.adapters.driven.http

import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.JsonConvertException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.io.IOException

/** Единый формат ошибок backend (RFC 7807 ProblemDetail). */
@Serializable
data class ProblemDetail(
    val type: String = "",
    val title: String = "",
    val status: Int = 0,
    val detail: String = "",
)

private val problemJson = Json { ignoreUnknownKeys = true }

/** Преобразует исключение в человекочитаемое сообщение для UI. */
fun Throwable.toUserMessage(): String = when (this) {
    is HttpRequestTimeoutException -> "Превышено время ожидания ответа сервера"
    is JsonConvertException, is SerializationException -> "Некорректный ответ сервера"
    is ResponseException -> statusMessage(response.status.value)
    is IOException -> "Нет соединения с сервером. Проверьте, что backend запущен"
    else -> message ?: "Неизвестная ошибка"
}

internal fun statusMessage(status: Int): String = when (status) {
    400 -> "Неверные данные запроса"
    401 -> "Неверный логин или пароль"
    403 -> "Нет доступа к этому действию"
    404 -> "Объект не найден"
    409 -> "Конфликт: такой объект уже существует"
    429 -> "Слишком много запросов, попробуйте позже"
    in 500..599 -> "Сервер временно недоступен"
    else -> "Ошибка сервера (код $status)"
}

internal fun String.parseProblemDetail(): String? = try {
    val pd = problemJson.decodeFromString<ProblemDetail>(this)
    pd.detail.takeIf { it.isNotBlank() } ?: pd.title.takeIf { it.isNotBlank() }
} catch (_: Exception) {
    null
}
