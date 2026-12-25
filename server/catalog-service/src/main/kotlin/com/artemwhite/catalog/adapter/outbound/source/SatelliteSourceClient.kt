package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.catalog.domain.models.CelestialCandidate
import com.artemwhite.catalog.domain.models.OrbitalElements
import com.artemwhite.catalog.domain.ports.outbound.CelestialObjectSource
import com.artemwhite.shared.model.NoradIds
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SatelliteSubcategory
import com.artemwhite.shared.model.enums.SourceType
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.time.Duration

/**
 * Источник искусственных спутников Земли (CelesTrak). Запрашивает активный TLE-набор
 * `gp.php?GROUP=active&FORMAT=tle` — поток из групп по 3 строки (имя, line1, line2) —
 * и превращает каждый спутник в кандидата каталога с детерминированным UUID из NORAD id,
 * поэтому один и тот же спутник получает одинаковый id в catalog-service и
 * satellite-service. Ключ не требуется (CelesTrak публичен).
 */
@Component
class SatelliteSourceClient(
    @Value("\${celestrak.url:https://celestrak.org/NORAD/elements/gp.php?GROUP=active&FORMAT=tle}") private val url: String,
    @Value("\${celestrak.timeout-ms:10000}") private val timeoutMs: Long,
) : CelestialObjectSource {
    private val log = LoggerFactory.getLogger(SatelliteSourceClient::class.java)
    private val client: RestClient =
        RestClient.builder()
            .requestFactory(
                SimpleClientHttpRequestFactory().apply {
                    setConnectTimeout(Duration.ofMillis(timeoutMs))
                    setReadTimeout(Duration.ofMillis(timeoutMs))
                },
            ).build()

    override fun fetch(): List<CelestialCandidate> {
        val body =
            client.get()
                .uri(url)
                .retrieve()
                .body(String::class.java)
                ?: throw IllegalStateException("CelesTrak returned an empty response")
        val candidates = parseResponse(body)
        log.info("Fetched {} satellites from CelesTrak", candidates.size)
        return candidates
    }

    /**
     * Разбирает TLE-поток CelesTrak. Формат — группы по 3 строки: имя (line 0),
     * line1 и line2. Строки с невалидными идентификаторами или средним движением
     * пропускаются, чтобы одна битая запись не валила весь синк.
     */
    fun parseResponse(body: String): List<CelestialCandidate> {
        val lines = body.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val candidates = mutableListOf<CelestialCandidate>()
        var i = 0
        while (i + 2 < lines.size) {
            val name = lines[i]
            val line1 = lines[i + 1]
            val line2 = lines[i + 2]
            if (line1.startsWith("1 ") && line2.startsWith("2 ")) {
                val noradId = parseNoradId(line1)
                val meanMotion = parseMeanMotion(line2)
                if (noradId != null && meanMotion != null && meanMotion > 0.0) {
                    candidates += toCandidate(name, noradId, meanMotion)
                }
                i += 3
            } else {
                i += 1
            }
        }
        return candidates
    }

    /** Собирает кандидата каталога из имени и двух орбитальных величин TLE. */
    fun toCandidate(
        name: String,
        noradId: Int,
        meanMotionRevPerDay: Double,
    ): CelestialCandidate =
        CelestialCandidate(
            id = NoradIds.toObjectId(noradId),
            name = name,
            category = ObjectCategory.SATELLITE,
            subcategory = subcategoryFor(noradId),
            description = "Искусственный спутник Земли (NORAD $noradId).",
            sourceId = noradId.toString(),
            sourceType = SourceType.CELESTRAK,
            orbitalElements = orbitalElements(meanMotionRevPerDay),
        )

    /** Подкатегория спутника по курируемой таблице NORAD id; null — неизвестен. */
    fun subcategoryFor(noradId: Int): SatelliteSubcategory? = SUBCATEGORIES[noradId]

    /**
     * Орбитальные элементы из среднего движения `n` (об/сутки): период `T = 1/n`
     * (сутки) и большая полуось круговой орбиты из закона Кеплера
     * `a = (μ / ω²)^(1/3)`, где `ω = n · 2π / 86400` рад/с.
     */
    fun orbitalElements(meanMotionRevPerDay: Double): OrbitalElements =
        OrbitalElements(
            semiMajorAxisAu = semiMajorAxisAu(meanMotionRevPerDay),
            eccentricity = null,
            inclinationDeg = null,
            nodeDeg = null,
            argumentOfPeriapsisDeg = null,
            meanAnomalyDeg = null,
            periodDays = 1.0 / meanMotionRevPerDay,
        )

    private fun semiMajorAxisAu(meanMotionRevPerDay: Double): Double {
        val meanMotionRadPerSec = meanMotionRevPerDay * 2.0 * Math.PI / SECONDS_PER_DAY
        val semiMajorAxisKm = Math.cbrt(EARTH_MU_KM3_S2 / (meanMotionRadPerSec * meanMotionRadPerSec))
        return semiMajorAxisKm / KM_PER_AU
    }

    private fun parseNoradId(line1: String): Int? =
        if (line1.length >= 7) line1.substring(2, 7).trim().toIntOrNull() else null

    private fun parseMeanMotion(line2: String): Double? =
        if (line2.length >= 63) line2.substring(52, 63).trim().toDoubleOrNull() else null

    companion object {
        /** Геоцентрическая гравитационная постоянная, км³/с². */
        private const val EARTH_MU_KM3_S2 = 398_600.4418

        private const val SECONDS_PER_DAY = 86_400.0

        /** Километров в одной астрономической единице. */
        private const val KM_PER_AU = 149_597_870.7

        /**
         * Курируемая таблица «известных» спутников: NORAD id → подкатегория.
         * Неполная — неизвестные id остаются null, а описание подкатегории задаёт
         * администратор через обычный процесс каталогизации.
         */
        private val SUBCATEGORIES: Map<Int, SatelliteSubcategory> =
            mapOf(
                // Орбитальные станции.
                25544 to SatelliteSubcategory.STATION, // ISS (ZARYA)
                48274 to SatelliteSubcategory.STATION, // TIANGONG
                // Научные обсерватории и телескопы.
                20580 to SatelliteSubcategory.SCIENTIFIC, // HST — телескоп «Хаббл»
                25880 to SatelliteSubcategory.SCIENTIFIC, // Chandra
                50463 to SatelliteSubcategory.SCIENTIFIC, // JWST
                // Навигация — созвездие GPS NAVSTAR.
                44506 to SatelliteSubcategory.NAVIGATION, // GPS III SV01
                37753 to SatelliteSubcategory.NAVIGATION, // GPS IIF-1
                // Метеорологические.
                25338 to SatelliteSubcategory.WEATHER, // NOAA 15
                28654 to SatelliteSubcategory.WEATHER, // NOAA 18
                33591 to SatelliteSubcategory.WEATHER, // NOAA 19
                43013 to SatelliteSubcategory.WEATHER, // NOAA 20
                // Дистанционное зондирование Земли.
                39084 to SatelliteSubcategory.EARTH_OBSERVATION, // Landsat 8
                49260 to SatelliteSubcategory.EARTH_OBSERVATION, // Landsat 9
                40697 to SatelliteSubcategory.EARTH_OBSERVATION, // Sentinel-2A
            )
    }
}
