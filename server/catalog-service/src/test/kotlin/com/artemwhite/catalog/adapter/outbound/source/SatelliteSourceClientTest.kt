package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.shared.model.NoradIds
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SatelliteSubcategory
import com.artemwhite.shared.model.enums.SourceType
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.jupiter.api.Test
import java.util.Locale

class SatelliteSourceClientTest {
    private val client = SatelliteSourceClient(url = "https://example.invalid", timeoutMs = 1000)

    @Test
    fun `maps well-known NORAD ids to their subcategory`() {
        assertThat(client.subcategoryFor(25544)).isEqualTo(SatelliteSubcategory.STATION)
        assertThat(client.subcategoryFor(48274)).isEqualTo(SatelliteSubcategory.STATION)
        assertThat(client.subcategoryFor(20580)).isEqualTo(SatelliteSubcategory.SCIENTIFIC)
        assertThat(client.subcategoryFor(44506)).isEqualTo(SatelliteSubcategory.NAVIGATION)
        assertThat(client.subcategoryFor(33591)).isEqualTo(SatelliteSubcategory.WEATHER)
        assertThat(client.subcategoryFor(39084)).isEqualTo(SatelliteSubcategory.EARTH_OBSERVATION)
    }

    @Test
    fun `returns null subcategory for an unknown NORAD id`() {
        assertThat(client.subcategoryFor(123456)).isNull()
    }

    @Test
    fun `derives period in days and semi-major axis from mean motion`() {
        val elements = client.orbitalElements(15.5)

        assertThat(elements.periodDays).isCloseTo(1.0 / 15.5, within(1e-9))
        // ISS: n = 15.5 об/сут → a ≈ 6797 км ≈ 4.543e-5 а.е.
        assertThat(elements.semiMajorAxisAu).isCloseTo(4.543e-5, within(1e-6))
        assertThat(elements.eccentricity).isNull()
        assertThat(elements.inclinationDeg).isNull()
        assertThat(elements.nodeDeg).isNull()
        assertThat(elements.argumentOfPeriapsisDeg).isNull()
        assertThat(elements.meanAnomalyDeg).isNull()
    }

    @Test
    fun `builds a satellite candidate with a deterministic catalog id`() {
        val candidate = client.toCandidate("ISS (ZARYA)", 25544, 15.5)

        assertThat(candidate.category).isEqualTo(ObjectCategory.SATELLITE)
        assertThat(candidate.sourceType).isEqualTo(SourceType.CELESTRAK)
        assertThat(candidate.sourceId).isEqualTo("25544")
        assertThat(candidate.name).isEqualTo("ISS (ZARYA)")
        assertThat(candidate.subcategory).isEqualTo(SatelliteSubcategory.STATION)
        assertThat(candidate.id).isEqualTo(NoradIds.toObjectId(25544))
        assertThat(candidate.orbitalElements!!.periodDays).isCloseTo(1.0 / 15.5, within(1e-9))
    }

    @Test
    fun `parses a three-line TLE group into a candidate`() {
        val body =
            listOf(
                "ISS (ZARYA)",
                line1(25544),
                line2(15.5),
                "NOAA 19",
                line1(33591),
                line2(14.1),
            ).joinToString("\n")

        val result = client.parseResponse(body)

        assertThat(result).hasSize(2)
        assertThat(result[0].sourceId).isEqualTo("25544")
        assertThat(result[0].subcategory).isEqualTo(SatelliteSubcategory.STATION)
        assertThat(result[1].sourceId).isEqualTo("33591")
        assertThat(result[1].subcategory).isEqualTo(SatelliteSubcategory.WEATHER)
    }

    @Test
    fun `skips a stray title line and keeps parsing the rest`() {
        val body =
            listOf(
                "random junk",
                "ISS (ZARYA)",
                line1(25544),
                line2(15.5),
            ).joinToString("\n")

        val result = client.parseResponse(body)

        assertThat(result).hasSize(1)
        assertThat(result[0].sourceId).isEqualTo("25544")
    }

    private fun line1(noradId: Int): String {
        val chars = CharArray(69) { ' ' }
        chars[0] = '1'
        noradId.toString().padStart(5, '0').forEachIndexed { i, c -> chars[2 + i] = c }
        "24".forEachIndexed { i, c -> chars[18 + i] = c }
        String.format(Locale.US, "%012.8f", 100.0).forEachIndexed { i, c -> chars[20 + i] = c }
        chars[68] = '0'
        return String(chars)
    }

    private fun line2(meanMotion: Double): String {
        val chars = CharArray(69) { ' ' }
        chars[0] = '2'
        "25544".forEachIndexed { i, c -> chars[2 + i] = c }
        String.format(Locale.US, "%8.4f", 51.6416).forEachIndexed { i, c -> chars[8 + i] = c }
        String.format(Locale.US, "%8.4f", 35.1234).forEachIndexed { i, c -> chars[17 + i] = c }
        String.format(Locale.US, "%8.4f", 45.6789).forEachIndexed { i, c -> chars[34 + i] = c }
        String.format(Locale.US, "%8.4f", 314.3210).forEachIndexed { i, c -> chars[43 + i] = c }
        String.format(Locale.US, "%11.8f", meanMotion).forEachIndexed { i, c -> chars[52 + i] = c }
        chars[68] = '0'
        return String(chars)
    }
}
