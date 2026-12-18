package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.catalog.domain.models.CelestialCandidate
import com.artemwhite.catalog.domain.models.OrbitalElements
import com.artemwhite.catalog.domain.ports.outbound.CelestialObjectSource
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SourceType
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import java.time.Duration
import java.util.Locale

/**
 * Источник тел Солнечной системы (JPL Horizons). Запрашивает гелиоцентрические
 * оскулирующие элементы для фиксированного набора крупных тел (Солнце и планеты)
 * и дополняет их курируемым списком крупных лун с планетоцентрическими элементами.
 * Ключ не требуется (Horizons публичен).
 */
@Component
class HorizonsClient(
    @Value("\${nasa.horizons.url:https://ssd.jpl.nasa.gov/api/horizons.api}") private val url: String,
    @Value("\${nasa.horizons.timeout-ms:8000}") private val timeoutMs: Long,
) : CelestialObjectSource {
    private val log = LoggerFactory.getLogger(HorizonsClient::class.java)
    private val client: RestClient =
        RestClient.builder()
            .requestFactory(
                SimpleClientHttpRequestFactory().apply {
                    setConnectTimeout(Duration.ofMillis(timeoutMs))
                    setReadTimeout(Duration.ofMillis(timeoutMs))
                },
            ).build()

    override fun fetch(): List<CelestialCandidate> {
        val planets =
            BODIES.mapNotNull { body ->
                try {
                    val text = fetchElements(body.command)
                    body.toCandidate(parseElements(text))
                } catch (e: RuntimeException) {
                    log.warn("Horizons fetch failed for {}", body.name, e)
                    null
                }
            }
        val moons = MOONS.map { it.toCandidate() }
        return (planets + moons).also { log.info("Fetched {} solar-system bodies from Horizons", it.size) }
    }

    private fun fetchElements(command: String): String {
        val requestUrl = "$url?format=text&COMMAND=%27$command%27&EPHEM_TYPE=ELEMENTS&CENTER=%27500@10%27&OUT_UNITS=AU-D"
        return client.get().uri(requestUrl).retrieve().body(String::class.java)
            ?: throw IllegalStateException("Horizons returned an empty response for $command")
    }

    /**
     * Извлекает оскулирующие орбитальные элементы из текстового ответа Horizons.
     * Возвращает null, если не удалось найти большую полуось (ответ невалиден).
     */
    fun parseElements(body: String): OrbitalElements? {
        fun read(pattern: Regex): Double? = pattern.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
        val a = read(Regex("""A =\s*([-\d.E+]+)""")) ?: return null
        return OrbitalElements(
            semiMajorAxisAu = a,
            eccentricity = read(Regex("""EC=\s*([-\d.E+]+)""")),
            inclinationDeg = read(Regex("""IN=\s*([-\d.E+]+)""")),
            nodeDeg = read(Regex("""OM=\s*([-\d.E+]+)""")),
            argumentOfPeriapsisDeg = read(Regex("""W\s*=\s*([-\d.E+]+)""")),
            meanAnomalyDeg = read(Regex("""MA=\s*([-\d.E+]+)""")),
            periodDays = read(Regex("""PR=\s*([-\d.E+]+)""")),
        )
    }

    private fun HorizonsBody.toCandidate(elements: OrbitalElements?): CelestialCandidate =
        CelestialCandidate(
            name = name,
            category = category,
            description = elements?.let { description + orbitalDescription(it) } ?: description,
            sourceId = sourceId,
            sourceType = SourceType.NASA_HORIZONS,
            orbitalElements = elements,
        )

    private fun MoonBody.toCandidate(): CelestialCandidate =
        CelestialCandidate(
            name = name,
            category = ObjectCategory.MOON,
            description = "$description T=${periodDays.fmt3()} сут.",
            sourceId = sourceId,
            sourceType = SourceType.NASA_HORIZONS,
            orbitalElements =
                OrbitalElements(
                    semiMajorAxisAu = semiMajorAxisAu,
                    eccentricity = null,
                    inclinationDeg = null,
                    nodeDeg = null,
                    argumentOfPeriapsisDeg = null,
                    meanAnomalyDeg = meanAnomalyDeg,
                    periodDays = periodDays,
                ),
            parentSourceId = parentSourceId,
            parentSourceType = SourceType.NASA_HORIZONS,
        )

    private fun orbitalDescription(e: OrbitalElements): String =
        " a=${e.semiMajorAxisAu?.fmt3() ?: "—"} а.е., e=${e.eccentricity?.fmt3() ?: "—"}, T=${e.periodDays?.fmt3() ?: "—"} сут."

    private data class HorizonsBody(
        val command: String,
        val name: String,
        val category: ObjectCategory,
        val sourceId: String,
        val description: String,
    )

    private data class MoonBody(
        val name: String,
        val sourceId: String,
        val parentSourceId: String,
        val semiMajorAxisAu: Double,
        val periodDays: Double,
        val meanAnomalyDeg: Double,
        val description: String,
    )

    companion object {
        private val BODIES: List<HorizonsBody> =
            listOf(
                HorizonsBody("10", "Солнце", ObjectCategory.STAR, "HORIZONS:10", "Солнце — звезда, центральное тело Солнечной системы."),
                HorizonsBody("199", "Меркурий", ObjectCategory.PLANET, "HORIZONS:199", "Меркурий — ближайшая к Солнцу планета."),
                HorizonsBody("299", "Венера", ObjectCategory.PLANET, "HORIZONS:299", "Венера — вторая планета от Солнца."),
                HorizonsBody("399", "Земля", ObjectCategory.PLANET, "HORIZONS:399", "Земля — третья планета от Солнца, дом человечества."),
                HorizonsBody("499", "Марс", ObjectCategory.PLANET, "HORIZONS:499", "Марс — четвёртая планета, «красная планета»."),
                HorizonsBody("599", "Юпитер", ObjectCategory.PLANET, "HORIZONS:599", "Юпитер — крупнейшая планета Солнечной системы."),
                HorizonsBody("699", "Сатурн", ObjectCategory.PLANET, "HORIZONS:699", "Сатурн — планета-гигант с системой колец."),
                HorizonsBody("799", "Уран", ObjectCategory.PLANET, "HORIZONS:799", "Уран — ледяной гигант с наклонённой осью вращения."),
                HorizonsBody("899", "Нептун", ObjectCategory.PLANET, "HORIZONS:899", "Нептун — самая дальняя планета Солнечной системы."),
            )

        // Крупные луны планет. Элементы планетоцентрические: parentSourceId — планета,
        // semiMajorAxisAu переведена из км (1 а.е. = 149_597_870.7 км). Период и средняя
        // аномалия дают реальную (1:1) угловую скорость фазы на карте.
        private val MOONS: List<MoonBody> =
            listOf(
                MoonBody("Луна", "HORIZONS:301", "HORIZONS:399", 0.00257, 27.322, 120.0, "Луна — естественный спутник Земли."),
                MoonBody("Фобос", "HORIZONS:401", "HORIZONS:499", 0.0000627, 0.319, 40.0, "Фобос — ближайший спутник Марса."),
                MoonBody("Деймос", "HORIZONS:402", "HORIZONS:499", 0.000157, 1.263, 210.0, "Деймос — второй спутник Марса."),
                MoonBody("Ио", "HORIZONS:501", "HORIZONS:599", 0.00282, 1.769, 15.0, "Ио — вулканически активный спутник Юпитера."),
                MoonBody("Европа", "HORIZONS:502", "HORIZONS:599", 0.00449, 3.551, 90.0, "Европа — ледяной спутник Юпитера."),
                MoonBody("Ганимед", "HORIZONS:503", "HORIZONS:599", 0.00715, 7.155, 300.0, "Ганимед — крупнейший спутник Солнечной системы."),
                MoonBody("Каллисто", "HORIZONS:504", "HORIZONS:599", 0.01258, 16.689, 200.0, "Каллисто — спутник Юпитера."),
                MoonBody("Мимас", "HORIZONS:601", "HORIZONS:699", 0.00124, 0.942, 75.0, "Мимас — спутник Сатурна."),
                MoonBody("Энцелад", "HORIZONS:602", "HORIZONS:699", 0.00159, 1.370, 140.0, "Энцелад — ледяной спутник Сатурна."),
                MoonBody("Тефия", "HORIZONS:603", "HORIZONS:699", 0.00197, 1.888, 250.0, "Тефия — спутник Сатурна."),
                MoonBody("Диона", "HORIZONS:604", "HORIZONS:699", 0.00252, 2.737, 330.0, "Диона — спутник Сатурна."),
                MoonBody("Рея", "HORIZONS:605", "HORIZONS:699", 0.00352, 4.518, 60.0, "Рея — спутник Сатурна."),
                MoonBody("Титан", "HORIZONS:606", "HORIZONS:699", 0.00817, 15.945, 175.0, "Титан — крупнейший спутник Сатурна."),
                MoonBody("Япет", "HORIZONS:608", "HORIZONS:699", 0.0238, 79.32, 20.0, "Япет — спутник Сатурна."),
                MoonBody("Миранда", "HORIZONS:705", "HORIZONS:799", 0.000865, 1.413, 110.0, "Миранда — спутник Урана."),
                MoonBody("Ариэль", "HORIZONS:701", "HORIZONS:799", 0.00128, 2.520, 45.0, "Ариэль — спутник Урана."),
                MoonBody("Умбриэль", "HORIZONS:702", "HORIZONS:799", 0.00178, 4.144, 280.0, "Умбриэль — спутник Урана."),
                MoonBody("Титания", "HORIZONS:703", "HORIZONS:799", 0.00291, 8.706, 195.0, "Титания — крупнейший спутник Урана."),
                MoonBody("Оберон", "HORIZONS:704", "HORIZONS:799", 0.00390, 13.46, 320.0, "Оберон — спутник Урана."),
                MoonBody("Тритон", "HORIZONS:801", "HORIZONS:899", 0.00237, 5.877, 85.0, "Тритон — крупнейший спутник Нептуна."),
                MoonBody("Нереида", "HORIZONS:802", "HORIZONS:899", 0.03685, 360.14, 155.0, "Нереида — спутник Нептуна."),
            )
    }
}

private fun Double.fmt3(): String = String.format(Locale.US, "%.3f", this)
