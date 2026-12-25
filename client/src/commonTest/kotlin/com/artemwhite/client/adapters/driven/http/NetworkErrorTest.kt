package com.artemwhite.client.adapters.driven.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.JsonConvertException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkErrorTest {

    @Test
    fun timeoutMapsToRussianMessage() {
        val e = HttpRequestTimeoutException(HttpRequestBuilder())
        assertEquals("Превышено время ожидания ответа сервера", e.toUserMessage())
    }

    @Test
    fun jsonConvertExceptionMapsToInvalidResponse() {
        assertEquals("Некорректный ответ сервера", JsonConvertException("bad json").toUserMessage())
    }

    @Test
    fun serializationExceptionMapsToInvalidResponse() {
        assertEquals("Некорректный ответ сервера", SerializationException("boom").toUserMessage())
    }

    @Test
    fun ioExceptionMapsToNoConnection() {
        assertEquals("Нет соединения с сервером. Проверьте, что backend запущен", IOException("connection refused").toUserMessage())
    }

    @Test
    fun responseExceptionMapsToStatusMessage() = runTest {
        val engine = MockEngine { respond("", HttpStatusCode.NotFound) }
        val client = HttpClient(engine) { expectSuccess = true }
        val exception: ResponseException? = try {
            client.get("http://example.com/missing")
            null
        } catch (e: ResponseException) {
            e
        }
        assertEquals(statusMessage(404), assertIs<ResponseException>(exception).toUserMessage())
    }

    @Test
    fun unknownExceptionUsesItsMessage() {
        assertEquals("custom", RuntimeException("custom").toUserMessage())
    }

    @Test
    fun unknownExceptionWithoutMessageFallsBack() {
        assertEquals("Неизвестная ошибка", RuntimeException().toUserMessage())
    }

    @Test
    fun statusMessageCoversEachCodeBranch() {
        assertEquals("Неверные данные запроса", statusMessage(400))
        assertEquals("Неверный логин или пароль", statusMessage(401))
        assertEquals("Нет доступа к этому действию", statusMessage(403))
        assertEquals("Объект не найден", statusMessage(404))
        assertEquals("Конфликт: такой объект уже существует", statusMessage(409))
        assertEquals("Слишком много запросов, попробуйте позже", statusMessage(429))
        assertEquals("Сервер временно недоступен", statusMessage(500))
        assertEquals("Сервер временно недоступен", statusMessage(503))
        assertEquals("Сервер временно недоступен", statusMessage(599))
        assertEquals("Ошибка сервера (код 418)", statusMessage(418))
        assertEquals("Ошибка сервера (код 600)", statusMessage(600))
    }

    @Test
    fun problemDetailParsesDetailThenTitleThenNull() {
        assertEquals("no such object", """{"detail":"no such object","title":"t"}""".parseProblemDetail())
        assertEquals("the title", """{"title":"the title"}""".parseProblemDetail())
        assertNull("""not json""".parseProblemDetail())
        assertNull("""{"type":"about:blank"}""".parseProblemDetail())
    }
}
