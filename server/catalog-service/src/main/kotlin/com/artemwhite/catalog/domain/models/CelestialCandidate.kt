package com.artemwhite.catalog.domain.models

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SatelliteSubcategory
import com.artemwhite.shared.model.enums.SourceType
import java.util.UUID

/**
 * Объект, полученный от внешнего источника небесных данных (Horizons, NeoWs,
 * Exoplanet Archive, SBDB, CelesTrak) и готовый к внесению в каталог. Источник задаёт
 * стабильный [sourceId] — по нему синк идемпотентен (повторный запуск не дублирует записи).
 *
 * [orbitalElements] — орбитальные элементы тела (для тел Солнечной системы и спутников).
 * [parentSourceId]/[parentSourceType] — ссылка на родительский объект (планету для
 * спутника/луны), резолвится в UUID в use case'е синка.
 * [subcategory] — подкатегория для [ObjectCategory.SATELLITE]; null для прочих категорий.
 * [id] — стабильный UUID объекта, если источник сам его задаёт (например, спутники
 * CelesTrak выводят id из NORAD id, чтобы catalog-service и satellite-service
 * ссылались на один объект); null — синк сгенерирует случайный UUID.
 */
data class CelestialCandidate(
    val name: String,
    val category: ObjectCategory,
    val description: String,
    val sourceId: String,
    val sourceType: SourceType,
    val orbitalElements: OrbitalElements? = null,
    val parentSourceId: String? = null,
    val parentSourceType: SourceType? = null,
    val subcategory: SatelliteSubcategory? = null,
    val id: UUID? = null,
)
