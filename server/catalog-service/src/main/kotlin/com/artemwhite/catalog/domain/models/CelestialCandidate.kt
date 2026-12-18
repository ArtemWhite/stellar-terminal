package com.artemwhite.catalog.domain.models

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.SourceType

/**
 * Объект, полученный от внешнего источника небесных данных (Horizons, NeoWs,
 * Exoplanet Archive, SBDB) и готовый к внесению в каталог. Источник задаёт стабильный
 * [sourceId] — по нему синк идемпотентен (повторный запуск не дублирует записи).
 *
 * [orbitalElements] — орбитальные элементы тела (для тел Солнечной системы).
 * [parentSourceId]/[parentSourceType] — ссылка на родительский объект (планету для
 * спутника/луны), резолвится в UUID в use case'е синка.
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
)
