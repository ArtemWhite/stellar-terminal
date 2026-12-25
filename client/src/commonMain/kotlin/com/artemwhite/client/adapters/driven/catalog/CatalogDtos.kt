package com.artemwhite.client.adapters.driven.catalog

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import kotlinx.serialization.Serializable

/** Проводной DTO оскулирующих элементов орбиты (catalog-service). */
@Serializable
data class OrbitalElementsDto(
    val semiMajorAxisAu: Double? = null,
    val eccentricity: Double? = null,
    val inclinationDeg: Double? = null,
    val nodeDeg: Double? = null,
    val argumentOfPeriapsisDeg: Double? = null,
    val meanAnomalyDeg: Double? = null,
    val periodDays: Double? = null,
)

/** Проводной DTO космического объекта (catalog-service). */
@Serializable
data class CatalogObjectDto(
    val id: String,
    val name: String,
    val category: ObjectCategory,
    val subcategory: SatelliteSubcategory? = null,
    val description: String,
    val sourceId: String,
    val sourceType: SourceType,
    val status: ObjectStatus,
    val createdAt: String,
    val updatedAt: String,
    val orbitalElements: OrbitalElementsDto? = null,
    val parentObjectId: String? = null,
)

/** Проводной DTO страницы каталога (catalog-service `PageResult<T>`). */
@Serializable
data class CatalogPageDto(
    val items: List<CatalogObjectDto>,
    val page: Int,
    val size: Int,
    val total: Long,
)

fun OrbitalElementsDto.toDomain(): OrbitalElements = OrbitalElements(
    semiMajorAxisAu = semiMajorAxisAu,
    eccentricity = eccentricity,
    inclinationDeg = inclinationDeg,
    nodeDeg = nodeDeg,
    argumentOfPeriapsisDeg = argumentOfPeriapsisDeg,
    meanAnomalyDeg = meanAnomalyDeg,
    periodDays = periodDays,
)

fun CatalogObjectDto.toDomain(): SpaceObject = SpaceObject(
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
    orbitalElements = orbitalElements?.toDomain(),
    parentObjectId = parentObjectId,
)

fun CatalogPageDto.toDomain(): Page<SpaceObject> = Page(
    items = items.map { it.toDomain() },
    page = page,
    size = size,
    total = total,
)


fun OrbitalElements.toDto(): OrbitalElementsDto = OrbitalElementsDto(
    semiMajorAxisAu = semiMajorAxisAu,
    eccentricity = eccentricity,
    inclinationDeg = inclinationDeg,
    nodeDeg = nodeDeg,
    argumentOfPeriapsisDeg = argumentOfPeriapsisDeg,
    meanAnomalyDeg = meanAnomalyDeg,
    periodDays = periodDays,
)

fun SpaceObject.toDto(): CatalogObjectDto = CatalogObjectDto(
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
    orbitalElements = orbitalElements?.toDto(),
    parentObjectId = parentObjectId,
)
