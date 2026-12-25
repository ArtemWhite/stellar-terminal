package com.artemwhite.catalog.application.usecase

import com.artemwhite.catalog.domain.models.CelestialCandidate
import com.artemwhite.catalog.domain.models.OrbitalElements
import com.artemwhite.catalog.domain.models.SpaceObject
import com.artemwhite.catalog.domain.ports.outbound.CelestialObjectSource
import com.artemwhite.catalog.domain.ports.outbound.Clock
import com.artemwhite.catalog.testutil.FakeSpaceObjectRepository
import com.artemwhite.catalog.testutil.SpaceObjectFixtures.NOW
import com.artemwhite.catalog.testutil.SpaceObjectFixtures.ORBIT
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SatelliteSubcategory
import com.artemwhite.shared.model.enums.SourceType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.UUID

class SyncCelestialObjectsUseCaseTest {
    private val repository = FakeSpaceObjectRepository()
    private val clock = Clock { NOW }

    private fun useCase(sources: List<CelestialObjectSource>) =
        SyncCelestialObjectsUseCase(sources = sources, repository = repository, clock = clock)

    @Test
    fun `creates candidates that are not yet in the catalog`() {
        val source = CelestialObjectSource { listOf(candidate("Венера", ObjectCategory.PLANET, "HORIZONS:299")) }

        val report = useCase(listOf(source)).sync()

        assertThat(report.created).isEqualTo(1)
        assertThat(report.skipped).isZero()
        assertThat(report.failedSources).isZero()
        val saved = repository.findBySource(SourceType.NASA_HORIZONS, "HORIZONS:299")
        assertThat(saved).isNotNull
        assertThat(saved!!.name).isEqualTo("Венера")
        assertThat(saved.category).isEqualTo(ObjectCategory.PLANET)
    }

    @Test
    fun `updates an existing object instead of duplicating it`() {
        repository.save(existing("HORIZONS:299", SourceType.NASA_HORIZONS))
        val source = CelestialObjectSource { listOf(candidate("Венера", ObjectCategory.PLANET, "HORIZONS:299", orbitalElements = ORBIT)) }

        val report = useCase(listOf(source)).sync()

        assertThat(report.skipped).isEqualTo(1)
        assertThat(report.created).isZero()
        assertThat(report.failedSources).isZero()
        assertThat(repository.store).hasSize(1)
        assertThat(repository.findBySource(SourceType.NASA_HORIZONS, "HORIZONS:299")!!.orbitalElements).isEqualTo(ORBIT)
    }

    @Test
    fun `creates a candidate with orbital elements and a resolved parent`() {
        val earth = repository.save(existing("HORIZONS:399", SourceType.NASA_HORIZONS))
        val source =
            CelestialObjectSource {
                listOf(
                    candidate(
                        "Луна",
                        ObjectCategory.MOON,
                        "HORIZONS:301",
                        orbitalElements = ORBIT,
                        parentSourceId = "HORIZONS:399",
                        parentSourceType = SourceType.NASA_HORIZONS,
                    ),
                )
            }

        val report = useCase(listOf(source)).sync()

        assertThat(report.created).isEqualTo(1)
        val moon = repository.findBySource(SourceType.NASA_HORIZONS, "HORIZONS:301")
        assertThat(moon).isNotNull
        assertThat(moon!!.parentObjectId).isEqualTo(earth.id)
        assertThat(moon.orbitalElements).isEqualTo(ORBIT)
    }

    @Test
    fun `leaves parent null when the referenced parent is not in the catalog`() {
        val source =
            CelestialObjectSource {
                listOf(
                    candidate(
                        "Луна",
                        ObjectCategory.MOON,
                        "HORIZONS:301",
                        parentSourceId = "HORIZONS:399",
                        parentSourceType = SourceType.NASA_HORIZONS,
                    ),
                )
            }

        val report = useCase(listOf(source)).sync()

        assertThat(report.created).isEqualTo(1)
        assertThat(repository.findBySource(SourceType.NASA_HORIZONS, "HORIZONS:301")!!.parentObjectId).isNull()
    }

    @Test
    fun `isolates a failing source and reports it without losing the others`() {
        val good = CelestialObjectSource { listOf(candidate("Луна", ObjectCategory.MOON, "HORIZONS:301")) }
        val bad = CelestialObjectSource { throw RuntimeException("source down") }

        val report = useCase(listOf(good, bad)).sync()

        assertThat(report.created).isEqualTo(1)
        assertThat(report.skipped).isZero()
        assertThat(report.failedSources).isEqualTo(1)
        assertThat(repository.findBySource(SourceType.NASA_HORIZONS, "HORIZONS:301")).isNotNull
    }

    @Test
    fun `creates a satellite with a stable id and its subcategory`() {
        val sourceId = "25544"
        val stableId = UUID.fromString("00000000-0000-0000-0000-00000000ffff")
        val source =
            CelestialObjectSource {
                listOf(
                    CelestialCandidate(
                        name = "ISS (ZARYA)",
                        category = ObjectCategory.SATELLITE,
                        description = "Искусственный спутник Земли.",
                        sourceId = sourceId,
                        sourceType = SourceType.CELESTRAK,
                        subcategory = SatelliteSubcategory.STATION,
                        id = stableId,
                        orbitalElements = ORBIT,
                    ),
                )
            }

        val report = useCase(listOf(source)).sync()

        assertThat(report.created).isEqualTo(1)
        val saved = repository.findBySource(SourceType.CELESTRAK, sourceId)
        assertThat(saved).isNotNull
        assertThat(saved!!.id).isEqualTo(stableId)
        assertThat(saved.subcategory).isEqualTo(SatelliteSubcategory.STATION)
        assertThat(saved.orbitalElements).isEqualTo(ORBIT)
    }

    @Test
    fun `returns an empty report when there are no sources`() {
        val report = useCase(emptyList()).sync()

        assertThat(report.created).isZero()
        assertThat(report.skipped).isZero()
        assertThat(report.failedSources).isZero()
        assertThat(repository.store).isEmpty()
    }

    private fun candidate(
        name: String,
        category: ObjectCategory,
        sourceId: String,
        sourceType: SourceType = SourceType.NASA_HORIZONS,
        orbitalElements: OrbitalElements? = null,
        parentSourceId: String? = null,
        parentSourceType: SourceType? = null,
    ) =
        CelestialCandidate(
            name = name,
            category = category,
            description = "описание",
            sourceId = sourceId,
            sourceType = sourceType,
            orbitalElements = orbitalElements,
            parentSourceId = parentSourceId,
            parentSourceType = parentSourceType,
        )

    private fun existing(
        sourceId: String,
        sourceType: SourceType,
    ): SpaceObject =
        SpaceObject.create(
            id = UUID.randomUUID(),
            name = "Существующий",
            category = ObjectCategory.PLANET,
            subcategory = null,
            description = "описание",
            sourceId = sourceId,
            sourceType = sourceType,
            now = NOW,
        )
}
