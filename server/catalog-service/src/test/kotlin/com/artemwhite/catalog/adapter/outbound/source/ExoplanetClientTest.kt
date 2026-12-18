package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SourceType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ExoplanetClientTest {
    private val client = ExoplanetClient(url = "https://example.invalid", limit = 100, timeoutMs = 1000)

    @Test
    fun `maps a full TAP row to an EXOPLANET candidate`() {
        val candidate =
            client.toCandidate(
                ExoplanetRow(
                    name = "HD 209458 b",
                    hostname = "HD 209458",
                    discoveryMethod = "Transit",
                    orbitalPeriodDays = 3.524,
                    semiMajorAxisAu = 0.047,
                ),
            )

        assertThat(candidate).isNotNull
        assertThat(candidate!!.category).isEqualTo(ObjectCategory.EXOPLANET)
        assertThat(candidate.sourceType).isEqualTo(SourceType.NASA_EXOPLANET)
        assertThat(candidate.sourceId).isEqualTo("EXOPLANET:HD 209458 b")
        assertThat(candidate.description)
            .contains("звезда HD 209458", "метод: Transit", "T=3.524 сут", "a=0.047 а.е.")
        assertThat(candidate.orbitalElements).isNotNull
        assertThat(candidate.orbitalElements!!.semiMajorAxisAu).isEqualTo(0.047)
        assertThat(candidate.orbitalElements.periodDays).isEqualTo(3.524)
    }

    @Test
    fun `uses a generic description when no orbital data is present`() {
        val candidate = client.toCandidate(ExoplanetRow(name = "X b"))

        assertThat(candidate!!.description).isEqualTo("Экзопланета.")
    }

    @Test
    fun `returns null when the planet has no name`() {
        assertThat(client.toCandidate(ExoplanetRow(name = ""))).isNull()
    }
}
