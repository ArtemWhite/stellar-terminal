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
 * Источник малых тел (астероидов и комет) из JPL Small-Body Database Query API.
 * Массовый запрос оскулирующих элементов без ключа; отдаёт орбиты для рендера
 * «пояса» астероидов и траекторий комет.
 */
@Component
class SbdbClient(
    @Value("\${nasa.sbdb.url:https://ssd-api.jpl.nasa.gov/sbdb_query.api}") private val url: String,
    @Value("\${nasa.sbdb.limit:100}") private val limit: Int,
    @Value("\${nasa.sbdb.timeout-ms:10000}") private val timeoutMs: Long,
) : CelestialObjectSource {
    private val log = LoggerFactory.getLogger(SbdbClient::class.java)
    private val client: RestClient =
        RestClient.builder()
            .requestFactory(
                SimpleClientHttpRequestFactory().apply {
                    setConnectTimeout(Duration.ofMillis(timeoutMs))
                    setReadTimeout(Duration.ofMillis(timeoutMs))
                },
            ).build()

    override fun fetch(): List<CelestialCandidate> {
        val asteroids = fetchKind("a", ObjectCategory.ASTEROID)
        val comets = fetchKind("c", ObjectCategory.COMET)
        return (asteroids + comets).also { log.info("Fetched {} small bodies from SBDB", it.size) }
    }

    private fun fetchKind(sbKind: String, category: ObjectCategory): List<CelestialCandidate> =
        try {
            val query = "$url?fields=pdes,a,e,i,om,w,ma,per&sb-kind=$sbKind&limit=$limit&full-prec=true"
            val response = client.get().uri(query).retrieve().body(SbdbQueryResponse::class.java)
                ?: return emptyList()
            response.data.mapNotNull { toCandidate(it, response.fields, category) }
        } catch (e: RuntimeException) {
            log.warn("SBDB fetch failed for sb-kind={}", sbKind, e)
            emptyList()
        }

    /**
     * Собирает кандидата из строки ответа SBDB. `fields` — порядок колонок,
     * `row` — значения в том же порядке (значения — строки либо null).
     */
    fun toCandidate(
        row: List<String?>,
        fields: List<String>,
        category: ObjectCategory,
    ): CelestialCandidate? {
        val byName = fields.mapIndexedNotNull { idx, name -> if (idx < row.size) name to row[idx] else null }.toMap()
        val pdes = byName["pdes"]?.takeIf { it.isNotBlank() } ?: return null
        val elements =
            OrbitalElements(
                semiMajorAxisAu = byName["a"]?.toDoubleOrNull(),
                eccentricity = byName["e"]?.toDoubleOrNull(),
                inclinationDeg = byName["i"]?.toDoubleOrNull(),
                nodeDeg = byName["om"]?.toDoubleOrNull(),
                argumentOfPeriapsisDeg = byName["w"]?.toDoubleOrNull(),
                meanAnomalyDeg = byName["ma"]?.toDoubleOrNull(),
                periodDays = byName["per"]?.toDoubleOrNull(),
            )
        val kind = if (category == ObjectCategory.COMET) "Комета" else "Астероид"
        val orbital =
            buildString {
                elements.semiMajorAxisAu?.let { append(" a=${it.fmt3()} а.е.") }
                elements.periodDays?.let { append(" T=${it.fmt3()} сут.") }
            }
        return CelestialCandidate(
            name = pdes,
            category = category,
            description = "$kind Солнечной системы.$orbital",
            sourceId = "SBDB:$pdes",
            sourceType = SourceType.NASA_SBDB,
            orbitalElements = elements,
        )
    }
}

/** Ответ SBDB Query API: колонки [fields] и строки [data] (массив значений). */
data class SbdbQueryResponse(
    @JsonProperty("fields") val fields: List<String> = emptyList(),
    @JsonProperty("data") val data: List<List<String?>> = emptyList(),
)

private fun Double.fmt3(): String = String.format(Locale.US, "%.3f", this)
