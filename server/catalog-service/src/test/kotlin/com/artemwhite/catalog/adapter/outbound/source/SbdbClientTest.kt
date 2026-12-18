package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SourceType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SbdbClientTest {
    private val client = SbdbClient(url = "https://example.invalid", limit = 100, timeoutMs = 1000)
    private val fields = listOf("pdes", "a", "e", "i", "om", "w", "ma", "per")

    @Test
    fun `parses an asteroid row into an ASTEROID candidate`() {
        val candidate =
            client.toCandidate(
                row = listOf("1 Ceres", "2.766", "0.0789", "10.59", "80.25", "73.60", "356.4", "1680.4"),
                fields = fields,
                category = ObjectCategory.ASTEROID,
            )

        assertThat(candidate).isNotNull
        assertThat(candidate!!.category).isEqualTo(ObjectCategory.ASTEROID)
        assertThat(candidate.sourceType).isEqualTo(SourceType.NASA_SBDB)
        assertThat(candidate.sourceId).isEqualTo("SBDB:1 Ceres")
        assertThat(candidate.orbitalElements).isNotNull
        assertThat(candidate.orbitalElements!!.semiMajorAxisAu).isEqualTo(2.766)
        assertThat(candidate.orbitalElements.eccentricity).isEqualTo(0.0789)
        assertThat(candidate.orbitalElements.inclinationDeg).isEqualTo(10.59)
        assertThat(candidate.orbitalElements.nodeDeg).isEqualTo(80.25)
        assertThat(candidate.orbitalElements.argumentOfPeriapsisDeg).isEqualTo(73.60)
        assertThat(candidate.orbitalElements.meanAnomalyDeg).isEqualTo(356.4)
        assertThat(candidate.orbitalElements.periodDays).isEqualTo(1680.4)
    }

    @Test
    fun `parses a comet row into a COMET candidate`() {
        val candidate =
            client.toCandidate(
                row = listOf("1P/Halley", "17.834", "0.9671", "162.26", "58.42", "111.33", "38.38", "27500"),
                fields = fields,
                category = ObjectCategory.COMET,
            )

        assertThat(candidate).isNotNull
        assertThat(candidate!!.category).isEqualTo(ObjectCategory.COMET)
        assertThat(candidate.sourceId).isEqualTo("SBDB:1P/Halley")
        assertThat(candidate.description).contains("Комета")
    }

    @Test
    fun `returns null when the row has no primary designation`() {
        val candidate =
            client.toCandidate(
                row = listOf(null, "2.766"),
                fields = listOf("pdes", "a"),
                category = ObjectCategory.ASTEROID,
            )

        assertThat(candidate).isNull()
    }

    @Test
    fun `tolerates missing orbital fields as null`() {
        val candidate =
            client.toCandidate(
                row = listOf("9999 Test", "2.0"),
                fields = listOf("pdes", "a"),
                category = ObjectCategory.ASTEROID,
            )

        assertThat(candidate).isNotNull
        assertThat(candidate!!.orbitalElements!!.semiMajorAxisAu).isEqualTo(2.0)
        assertThat(candidate.orbitalElements.eccentricity).isNull()
        assertThat(candidate.orbitalElements.periodDays).isNull()
    }
}
