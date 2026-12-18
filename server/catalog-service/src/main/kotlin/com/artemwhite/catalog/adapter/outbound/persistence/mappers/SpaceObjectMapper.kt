package com.artemwhite.catalog.adapter.outbound.persistence.mappers

import com.artemwhite.catalog.adapter.outbound.persistence.entities.SpaceObjectEntity
import com.artemwhite.catalog.domain.models.OrbitalElements
import com.artemwhite.catalog.domain.models.SpaceObject

fun SpaceObjectEntity.toDomain(): SpaceObject {
    val elements =
        if (
            semiMajorAxisAu == null &&
            eccentricity == null &&
            inclinationDeg == null &&
            ascendingNodeDeg == null &&
            periapsisDeg == null &&
            meanAnomalyDeg == null &&
            periodDays == null
        ) {
            null
        } else {
            OrbitalElements(
                semiMajorAxisAu = semiMajorAxisAu,
                eccentricity = eccentricity,
                inclinationDeg = inclinationDeg,
                nodeDeg = ascendingNodeDeg,
                argumentOfPeriapsisDeg = periapsisDeg,
                meanAnomalyDeg = meanAnomalyDeg,
                periodDays = periodDays,
            )
        }
    return SpaceObject(
        id = id,
        name = name,
        category = category,
        subcategory = subcategory,
        description = description,
        sourceId = sourceId,
        sourceType = sourceType,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
        orbitalElements = elements,
        parentObjectId = parentObjectId,
    )
}

fun SpaceObject.toEntity(): SpaceObjectEntity {
    val elements = orbitalElements
    return SpaceObjectEntity(
        id = id,
        name = name,
        category = category,
        subcategory = subcategory,
        description = description,
        sourceId = sourceId,
        sourceType = sourceType,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
        semiMajorAxisAu = elements?.semiMajorAxisAu,
        eccentricity = elements?.eccentricity,
        inclinationDeg = elements?.inclinationDeg,
        ascendingNodeDeg = elements?.nodeDeg,
        periapsisDeg = elements?.argumentOfPeriapsisDeg,
        meanAnomalyDeg = elements?.meanAnomalyDeg,
        periodDays = elements?.periodDays,
        parentObjectId = parentObjectId,
    )
}
