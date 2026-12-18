package com.artemwhite.catalog.adapter.outbound.source

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SourceType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class NeoWsClientTest {
    private val client = NeoWsClient(url = "https://example.invalid", apiKey = "key", maxPages = 1, timeoutMs = 1000)

    @Test
    fun `maps a near-Earth asteroid to an ASTEROID candidate`() {
        val candidate =
            client.toCandidate(
                NeoWsObject(
                    id = "3542519",
                    name = "3542519 (2019 DW)",
                    designation = "2019 DW",
                    potentiallyHazardous = true,
                ),
            )

        assertThat(candidate).isNotNull
        assertThat(candidate!!.category).isEqualTo(ObjectCategory.ASTEROID)
        assertThat(candidate.sourceType).isEqualTo(SourceType.NASA_NEOWS)
        assertThat(candidate.sourceId).isEqualTo("NEOWS:3542519")
        assertThat(candidate.description).contains("Потенциально опасный")
    }

    @Test
    fun `classifies a periodic comet by its designation`() {
        val candidate = client.toCandidate(NeoWsObject(id = "900001", name = "1P/Halley"))

        assertThat(candidate!!.category).isEqualTo(ObjectCategory.COMET)
    }

    @Test
    fun `classifies a non-periodic comet by its C slash designation`() {
        val candidate = client.toCandidate(NeoWsObject(id = "900002", name = "C/2012 S1 (ISON)"))

        assertThat(candidate!!.category).isEqualTo(ObjectCategory.COMET)
    }

    @Test
    fun `falls back to designation when the name is blank`() {
        val candidate = client.toCandidate(NeoWsObject(id = "42", name = "", designation = "2024 YZ"))

        assertThat(candidate!!.name).isEqualTo("2024 YZ")
    }

    @Test
    fun `returns null when the object has no identifier`() {
        assertThat(client.toCandidate(NeoWsObject(id = "", name = "Безымянный"))).isNull()
    }
}
