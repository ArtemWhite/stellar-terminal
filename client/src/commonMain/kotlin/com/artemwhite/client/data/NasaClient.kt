package com.artemwhite.client.data

import com.artemwhite.client.platform.nasaApiKey
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Упрощённая модель ответа NASA Image & Video Library API. */
@Serializable
data class NasaCollection(val collection: NasaCollectionBody? = null)

@Serializable
data class NasaCollectionBody(val items: List<NasaItem> = emptyList())

@Serializable
data class NasaItem(
    val data: List<NasaItemData> = emptyList(),
    val links: List<NasaLink> = emptyList(),
)

@Serializable
data class NasaItemData(
    val title: String = "",
    val description: String = "",
    val nasa_id: String = "",
    val media_type: String = "",
)

@Serializable
data class NasaLink(
    val href: String = "",
    val rel: String = "",
    val render: String = "",
)

/** Найденное изображение NASA для показа в карточке объекта. */
data class NasaImage(
    val title: String,
    val description: String,
    val imageUrl: String,
)

/** Приоритет превью-размеров: от среднего к мелкому (без `~orig` — бывает TIF/многомегабайтным). */
private val IMAGE_SIZE_SUFFIXES = listOf("~large", "~medium", "~small", "~thumb")

private val RENDERABLE_IMAGE_EXTENSIONS = listOf(".jpg", ".jpeg", ".png", ".webp", ".gif")

private fun String.isRenderableImageUrl(): Boolean {
    val path = substringBefore('?').substringBefore('#').lowercase()
    return RENDERABLE_IMAGE_EXTENSIONS.any { path.endsWith(it) }
}

class NasaClient(engine: HttpClientEngine) {
    /** Ключ NASA API из gitignored `local.properties` (null на Android). */
    private val apiKey: String? = nasaApiKey()

    private val client = HttpClient(engine) {
        expectSuccess = false
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; isLenient = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
    }

    /**
     * Ищет изображение по имени объекта. Сбой (сеть, таймаут, плохой JSON, пустой
     * результат) тихо возвращает `null`: изображение опционально и не ломает карточку.
     */
    suspend fun searchImage(query: String): NasaImage? {
        if (query.isBlank()) return null
        return try {
            val response = client.get("https://images-api.nasa.gov/search") {
                // NASA просит идентифицировать клиент; UA по умолчанию может быть отклонён.
                header(HttpHeaders.UserAgent, "OrbitWatch/1.0")
                parameter("q", query.trim())
                parameter("media_type", "image")
                // images-api ключ не требует, но передаём api_key, если он задан:
                // он уже готов для api.nasa.gov-эндпоинтов и не ломает keyless-поиск.
                apiKey?.let { parameter("api_key", it) }
            }
            if (response.status.value !in 200..299) return null

            val items = response.body<NasaCollection>().collection?.items.orEmpty()
            items.firstNotNullOfOrNull { item ->
                val data = item.data.firstOrNull()
                val isImage = data == null || data.media_type.isBlank() || data.media_type == "image"
                if (!isImage) return@firstNotNullOfOrNull null
                val url = pickImageUrl(item.links) ?: return@firstNotNullOfOrNull null
                NasaImage(
                    title = data?.title.orEmpty(),
                    description = data?.description.orEmpty(),
                    imageUrl = url,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** Выбирает URL превью-изображения из массива `links`. */
    private fun pickImageUrl(links: List<NasaLink>): String? {
        if (links.isEmpty()) return null
        for (suffix in IMAGE_SIZE_SUFFIXES) {
            links.firstOrNull { it.href.contains(suffix) && it.href.isRenderableImageUrl() }
                ?.let { return it.href }
        }
        return links.firstOrNull { it.render == "image" && it.href.isRenderableImageUrl() }?.href
    }
}
