package com.artemwhite.catalog.adapter.outbound.source

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class HorizonsClientTest {
    private val client = HorizonsClient(url = "https://example.invalid", timeoutMs = 1000)

    @Test
    fun `parses osculating elements from a Horizons ELEMENTS response`() {
        val body =
            """
            EC= 4.883887577876702E-02 QR= 1.381527798369708E+00 IN= 1.303609697114185E+00
            OM= 1.005044221036984E+02 W = 2.735235115330254E+02 Tp=  2453000.500000000000
            N = 8.443472932217571E-01 MA= 2.611053093747566E+02 TA= 2.813723618347808E+02
            A = 5.202607915875402E+00 AD= 5.454662581727056E+00 PR= 4.332589994241459E+03
            """.trimIndent()

        val elements = client.parseElements(body)

        assertThat(elements).isNotNull
        assertThat(elements!!.semiMajorAxisAu).isEqualTo(5.202607915875402)
        assertThat(elements.eccentricity).isEqualTo(0.04883887577876702)
        assertThat(elements.periodDays).isEqualTo(4332.589994241459)
        assertThat(elements.inclinationDeg).isEqualTo(1.303609697114185)
        assertThat(elements.nodeDeg).isEqualTo(100.5044221036984)
        assertThat(elements.argumentOfPeriapsisDeg).isEqualTo(273.5235115330254)
        assertThat(elements.meanAnomalyDeg).isEqualTo(261.1053093747566)
    }

    @Test
    fun `returns null when the response has no semi-major axis`() {
        assertThat(client.parseElements("no orbital data here")).isNull()
    }

    @Test
    fun `fills optional elements with null when they are absent`() {
        val elements = client.parseElements("A = 1.0")

        assertThat(elements).isNotNull
        assertThat(elements!!.semiMajorAxisAu).isEqualTo(1.0)
        assertThat(elements.eccentricity).isNull()
        assertThat(elements.periodDays).isNull()
        assertThat(elements.inclinationDeg).isNull()
    }
}
