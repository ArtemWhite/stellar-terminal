package com.artemwhite.catalog.testutil

import com.artemwhite.catalog.domain.models.OrbitalElements
import com.artemwhite.catalog.domain.models.SpaceObject
import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.shared.model.enums.SatelliteSubcategory
import com.artemwhite.shared.model.enums.SourceType
import java.time.Instant
import java.util.UUID

object SpaceObjectFixtures {
    val NOW: Instant = Instant.parse("2026-01-01T00:00:00Z")
    val LATER: Instant = Instant.parse("2026-01-02T00:00:00Z")

    val ORBIT: OrbitalElements =
        OrbitalElements(
            semiMajorAxisAu = 5.2,
            eccentricity = 0.05,
            inclinationDeg = 1.3,
            nodeDeg = 100.5,
            argumentOfPeriapsisDeg = 273.5,
            meanAnomalyDeg = 261.1,
            periodDays = 4332.6,
        )

    fun satellite(
        id: UUID = UUID.randomUUID(),
        status: ObjectStatus = ObjectStatus.ACTIVE,
    ): SpaceObject =
        SpaceObject(
            id = id,
            name = "ISS",
            category = ObjectCategory.SATELLITE,
            subcategory = SatelliteSubcategory.SCIENTIFIC,
            description = "International Space Station",
            sourceId = "25544",
            sourceType = SourceType.CELESTRAK,
            status = status,
            createdAt = NOW,
            updatedAt = NOW,
        )

    fun planet(
        id: UUID = UUID.randomUUID(),
        name: String = "Юпитер",
        sourceId: String = "HORIZONS:599",
        orbitalElements: OrbitalElements = ORBIT,
        parentObjectId: UUID? = null,
    ): SpaceObject =
        SpaceObject(
            id = id,
            name = name,
            category = ObjectCategory.PLANET,
            subcategory = null,
            description = "Планета-гигант.",
            sourceId = sourceId,
            sourceType = SourceType.NASA_HORIZONS,
            status = ObjectStatus.ACTIVE,
            createdAt = NOW,
            updatedAt = NOW,
            orbitalElements = orbitalElements,
            parentObjectId = parentObjectId,
        )
}
