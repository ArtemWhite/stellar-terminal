package com.artemwhite.catalog.adapter.outbound.persistence.mappers

import com.artemwhite.catalog.adapter.outbound.persistence.entities.SpaceObjectEntity
import com.artemwhite.catalog.domain.models.OrbitalElements
import com.artemwhite.catalog.testutil.SpaceObjectFixtures.NOW
import com.artemwhite.catalog.testutil.SpaceObjectFixtures.planet
import com.artemwhite.catalog.testutil.SpaceObjectFixtures.satellite
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.shared.model.enums.SatelliteSubcategory
import com.artemwhite.shared.model.enums.SourceType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.UUID

class SpaceObjectMapperTest {
    @Test
    fun `maps an entity to a domain object`() {
        val entity =
            SpaceObjectEntity(
                id = UUID.randomUUID(),
                name = "ISS",
                category = ObjectCategory.SATELLITE,
                subcategory = SatelliteSubcategory.SCIENTIFIC,
                description = "International Space Station",
                sourceId = "25544",
                sourceType = SourceType.CELESTRAK,
                status = ObjectStatus.ACTIVE,
                createdAt = NOW,
                updatedAt = NOW,
                semiMajorAxisAu = null,
                eccentricity = null,
                inclinationDeg = null,
                ascendingNodeDeg = null,
                periapsisDeg = null,
                meanAnomalyDeg = null,
                periodDays = null,
                parentObjectId = null,
            )

        val domain = entity.toDomain()

        assertThat(domain.id).isEqualTo(entity.id)
        assertThat(domain.name).isEqualTo("ISS")
        assertThat(domain.category).isEqualTo(ObjectCategory.SATELLITE)
        assertThat(domain.subcategory).isEqualTo(SatelliteSubcategory.SCIENTIFIC)
        assertThat(domain.description).isEqualTo("International Space Station")
        assertThat(domain.sourceId).isEqualTo("25544")
        assertThat(domain.sourceType).isEqualTo(SourceType.CELESTRAK)
        assertThat(domain.status).isEqualTo(ObjectStatus.ACTIVE)
        assertThat(domain.createdAt).isEqualTo(NOW)
        assertThat(domain.updatedAt).isEqualTo(NOW)
    }

    @Test
    fun `maps a domain object to an entity`() {
        val domain = satellite()

        val entity = domain.toEntity()

        assertThat(entity.id).isEqualTo(domain.id)
        assertThat(entity.name).isEqualTo(domain.name)
        assertThat(entity.category).isEqualTo(domain.category)
        assertThat(entity.subcategory).isEqualTo(domain.subcategory)
        assertThat(entity.description).isEqualTo(domain.description)
        assertThat(entity.sourceId).isEqualTo(domain.sourceId)
        assertThat(entity.sourceType).isEqualTo(domain.sourceType)
        assertThat(entity.status).isEqualTo(domain.status)
        assertThat(entity.createdAt).isEqualTo(domain.createdAt)
        assertThat(entity.updatedAt).isEqualTo(domain.updatedAt)
    }

    @Test
    fun `maps orbital elements and parent to and from an entity`() {
        val parent = UUID.randomUUID()
        val domain = planet(parentObjectId = parent)

        val entity = domain.toEntity()

        assertThat(entity.semiMajorAxisAu).isEqualTo(5.2)
        assertThat(entity.eccentricity).isEqualTo(0.05)
        assertThat(entity.inclinationDeg).isEqualTo(1.3)
        assertThat(entity.ascendingNodeDeg).isEqualTo(100.5)
        assertThat(entity.periapsisDeg).isEqualTo(273.5)
        assertThat(entity.meanAnomalyDeg).isEqualTo(261.1)
        assertThat(entity.periodDays).isEqualTo(4332.6)
        assertThat(entity.parentObjectId).isEqualTo(parent)

        val restored = entity.toDomain()
        assertThat(restored.orbitalElements).isEqualTo(domain.orbitalElements)
        assertThat(restored.parentObjectId).isEqualTo(parent)
    }

    @Test
    fun `maps a null orbitalElements to null columns`() {
        val domain = satellite()

        val entity = domain.toEntity()

        assertThat(entity.semiMajorAxisAu).isNull()
        assertThat(entity.parentObjectId).isNull()
        assertThat(entity.toDomain().orbitalElements).isNull()
    }

    @Test
    fun `maps partial orbital elements without losing present values`() {
        val partial =
            OrbitalElements(
                semiMajorAxisAu = 1.0,
                eccentricity = null,
                inclinationDeg = null,
                nodeDeg = null,
                argumentOfPeriapsisDeg = null,
                meanAnomalyDeg = null,
                periodDays = 365.25,
            )
        val domain = planet(orbitalElements = partial)

        val restored = domain.toEntity().toDomain()

        assertThat(restored.orbitalElements).isEqualTo(partial)
    }
}
