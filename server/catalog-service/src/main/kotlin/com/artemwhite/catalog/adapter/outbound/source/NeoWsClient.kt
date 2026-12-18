package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.catalog.domain.models.CelestialCandidate
import com.artemwhite.catalog.domain.ports.outbound.CelestialObjectSource
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SourceType
import com.fasterxml.jackson.annotation.JsonProperty
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.time.Duration

/**
 * Источник сближающихся с Землёй объектов (NASA NeoWs). Пагинированный REST-источник,
 * требующий ключ api.nasa.gov (передаётся только через env `NASA_API_KEY`).
 * Астероиды и кометы различаются по обозначению в имени.
 */
@Component
class NeoWsClient(
    @Value("\${nasa.neows.url:https://api.nasa.gov/neo/rest/v1/neo/browse}") private val url: String,
    @Value("\${nasa.api-key:}") private val apiKey: String,
    @Value("\${nasa.neows.max-pages:5}") private val maxPages: Int,
    @Value("\${nasa.neows.timeout-ms:10000}") private val timeoutMs: Long,
) : CelestialObjectSource {
    private val log = LoggerFactory.getLogger(NeoWsClient::class.java)
    private val client: RestClient =
        RestClient.builder()
            .requestFactory(
                SimpleClientHttpRequestFactory().apply {
                    setConnectTimeout(Duration.ofMillis(timeoutMs))
                    setReadTimeout(Duration.ofMillis(timeoutMs))
                },
            ).build()

    override fun fetch(): List<CelestialCandidate> {
        if (apiKey.isBlank()) {
            log.warn("NASA API key (NASA_API_KEY) is not configured; skipping NeoWs sync")
            return emptyList()
        }
        val candidates = mutableListOf<CelestialCandidate>()
        var page = 0
        while (page < maxPages) {
            val response = fetchPage(page)
            response.nearEarthObjects.mapNotNullTo(candidates, ::toCandidate)
            if (page + 1 >= response.page.totalPages) break
            page++
        }
        log.info("Fetched {} near-Earth objects from NeoWs", candidates.size)
        return candidates
    }

    private fun fetchPage(page: Int): NeoWsBrowseResponse =
        client.get().uri("$url?api_key={apiKey}&page={page}", apiKey, page).retrieve().body(NeoWsBrowseResponse::class.java)
            ?: throw IllegalStateException("NeoWs returned an empty response for page $page")

    /** Собирает кандидата каталога из объекта NeoWs; null — если не хватает идентификатора. */
    fun toCandidate(dto: NeoWsObject): CelestialCandidate? {
        val id = dto.id
        val name = dto.name.ifBlank { dto.designation }.ifBlank { id }
        if (id.isBlank() || name.isBlank()) return null
        val category = if (isComet(name)) ObjectCategory.COMET else ObjectCategory.ASTEROID
        val hazard = if (dto.potentiallyHazardous) " Потенциально опасный." else ""
        return CelestialCandidate(
            name = name,
            category = category,
            description = "Околоземный объект (NEO).$hazard",
            sourceId = "NEOWS:$id",
            sourceType = SourceType.NASA_NEOWS,
        )
    }

    private fun isComet(name: String): Boolean =
        COMET_PATTERN.containsMatchIn(name) || name.contains("comet", ignoreCase = true)

    companion object {
        private val COMET_PATTERN = Regex("""\d+[PD]/|C/\d+""")
    }
}

data class NeoWsBrowseResponse(
    val page: NeoWsPage = NeoWsPage(),
    @JsonProperty("near_earth_objects") val nearEarthObjects: List<NeoWsObject> = emptyList(),
)

data class NeoWsPage(
    @JsonProperty("total_pages") val totalPages: Int = 0,
)

data class NeoWsObject(
    val id: String = "",
    val name: String = "",
    val designation: String = "",
    @JsonProperty("is_potentially_hazardous_asteroid") val potentiallyHazardous: Boolean = false,
    @JsonProperty("absolute_magnitude_h") val absoluteMagnitude: Double? = null,
)
