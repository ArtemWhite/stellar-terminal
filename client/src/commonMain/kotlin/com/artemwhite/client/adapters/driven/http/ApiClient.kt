package com.artemwhite.client.adapters.driven.http

import com.artemwhite.client.core.application.ApiResult
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/**
 * Единая точка доступа к REST-API трёх сервисов. Враппер над [HttpClient]:
 * настраивает JSON, таймауты, подставляет Authorization и маппит ошибки
 * в человекочитаемые сообщения.
 */
class ApiClient(engine: HttpClientEngine) {
    private val client = HttpClient(engine) {
        expectSuccess = false
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                    isLenient = true
                },
            )
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 30_000
        }
    }

    suspend internal inline fun <reified T> get(
        url: String,
        token: String? = null,
        noinline block: HttpRequestBuilder.() -> Unit = {},
    ): ApiResult<T> = safeCall {
        client.get(url) { auth(token); block() }.toResult()
    }

    suspend internal inline fun <reified T, reified B : Any> post(
        url: String,
        body: B,
        token: String? = null,
    ): ApiResult<T> = safeCall {
        client.post(url) { auth(token); contentType(ContentType.Application.Json); setBody(body) }.toResult()
    }

    suspend internal inline fun <reified T, reified B : Any> put(
        url: String,
        body: B,
        token: String? = null,
    ): ApiResult<T> = safeCall {
        client.put(url) { auth(token); contentType(ContentType.Application.Json); setBody(body) }.toResult()
    }

    suspend internal inline fun delete(url: String, token: String? = null): ApiResult<Unit> = safeCall {
        val response = client.delete(url) { auth(token) }
        if (response.status.value in 200..299) ApiResult.Success(Unit)
        else ApiResult.Failure(response.problemMessage(), response.status.value)
    }

    private fun HttpRequestBuilder.auth(token: String?) {
        if (token != null) header(HttpHeaders.Authorization, "Bearer $token")
    }

    private suspend inline fun <reified T> safeCall(
        crossinline call: suspend () -> ApiResult<T>,
    ): ApiResult<T> = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        ApiResult.Failure(e.toUserMessage())
    }

    private suspend inline fun <reified T> HttpResponse.toResult(): ApiResult<T> =
        if (status.value in 200..299) ApiResult.Success(body())
        else ApiResult.Failure(problemMessage(), status.value)

    private suspend fun HttpResponse.problemMessage(): String {
        val raw = runCatching { bodyAsText() }.getOrNull()
        val detail = raw?.parseProblemDetail()
        return detail ?: statusMessage(status.value)
    }
}
