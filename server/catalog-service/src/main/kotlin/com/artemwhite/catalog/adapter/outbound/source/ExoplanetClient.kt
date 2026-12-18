package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.catalog.domain.models.CelestialCandidate
import com.artemwhite.catalog.domain.models.OrbitalElements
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
import java.util.Locale

/**
 * Источник экзопланет (NASA Exoplanet Archive, TAP sync). Ключ не требуется.
 * Отдаёт подтверждённые планеты (`default_flag=1`) с базовыми параметрами орбиты.
 */
@Component
class ExoplanetClient(
    @Value("\${nasa.exoplanet.url:https://exoplanetarchive.ipac.caltech.edu/TAP/sync}") private val url: String,
    @Value("\${nasa.exoplanet.limit:100}") private val limit: Int,
    @Value("\${nasa.exoplanet.timeout-ms:10000}") private val timeoutMs: Long,
) : CelestialObjectSource {
    private val log = LoggerFactory.getLogger(ExoplanetClient::class.java)
    private val client: RestClient =
        RestClient.builder()
            .requestFactory(
                SimpleClientHttpRequestFactory().apply {
                    setConnectTimeout(Duration.ofMillis(timeoutMs))
                    setReadTimeout(Duration.ofMillis(timeoutMs))
                },
            ).build()

    override fun fetch(): List<CelestialCandidate> {
        val query =
            "select pl_name,hostname,discoverymethod,pl_orbper,pl_orbsmax from ps where default_flag=1 order by pl_name"
        val rows =
            client.get().uri("$url?query={query}&format=json", query).retrieve()
                .body(Array<ExoplanetRow>::class.java) ?: emptyArray()
        return rows.take(limit).mapNotNull(::toCandidate).also {
            log.info("Fetched {} exoplanets from the NASA Exoplanet Archive", it.size)
        }
    }

    /** Собирает кандидата каталога из строки TAP-ответа; null — если нет имени. */
    fun toCandidate(row: ExoplanetRow): CelestialCandidate? {
        val name = row.name
        if (name.isBlank()) return null
        val parts = mutableListOf<String>()
        if (row.hostname.isNotBlank()) parts += "звезда ${row.hostname}"
        if (row.discoveryMethod.isNotBlank()) parts += "метод: ${row.discoveryMethod}"
        row.orbitalPeriodDays?.let { parts += "T=${it.fmt3()} сут" }
        row.semiMajorAxisAu?.let { parts += "a=${it.fmt3()} а.е." }
        val description = if (parts.isEmpty()) "Экзопланета." else parts.joinToString(", ")
        return CelestialCandidate(
            name = name,
            category = ObjectCategory.EXOPLANET,
            description = description,
            sourceId = "EXOPLANET:$name",
            sourceType = SourceType.NASA_EXOPLANET,
            orbitalElements =
                OrbitalElements(
                    semiMajorAxisAu = row.semiMajorAxisAu,
                    eccentricity = null,
                    inclinationDeg = null,
                    nodeDeg = null,
                    argumentOfPeriapsisDeg = null,
                    meanAnomalyDeg = null,
                    periodDays = row.orbitalPeriodDays,
                ),
        )
    }
}

data class ExoplanetRow(
    @JsonProperty("pl_name") val name: String = "",
    val hostname: String = "",
    @JsonProperty("discoverymethod") val discoveryMethod: String = "",
    @JsonProperty("pl_orbper") val orbitalPeriodDays: Double? = null,
    @JsonProperty("pl_orbsmax") val semiMajorAxisAu: Double? = null,
)

private fun Double.fmt3(): String = String.format(Locale.US, "%.3f", this)
