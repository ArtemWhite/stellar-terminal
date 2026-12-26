package com.artemwhite.client.core.domain.satellite

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.core.domain.model.SpaceObject
import kotlinx.serialization.Serializable

/**
 * Тип космического объекта визуального слоя карты — используется в фильтрах, легенде,
 * карточках, рендере и счётчиках. Вводится поверх категории каталога
 * [ObjectCategory.SATELLITE]: «рои» (Starlink/OneWeb), навигация, погода,
 * геостационарный пояс и станции читаются как отдельные сущности, хотя в каталоге это
 * одна категория с подкатегориями. Данные API не меняются — тип выводится клиентом.
 */
@Serializable
enum class SpaceObjectType {
    STATION,   // космические станции (отдельный тип, отдельный цвет)
    STARLINK,
    ONEWEB,
    GNSS,      // GPS / GLONASS / Galileo / BeiDou
    WEATHER,
    GEO,       // геостационарный пояс
    OTHER_SAT, // прочие спутники
}

/** Режим отрисовки траектории одного типа спутников. */
@Serializable
enum class TrajectoryMode {
    NONE,          // без траекторий
    TAIL,          // короткий «хвост» позади каждого спутника
    FULL_ORBIT,    // полная орбита
    SELECTED_ONLY, // орбита только выбранного объекта
}

/**
 * Независимые настройки отображения одного типа спутников. На каждый тип — свой объект,
 * свой слайдер и свой бюджет отрисовки; изменение одного типа не трогает другие.
 */
@Serializable
data class SatelliteTypeSettings(
    val visible: Boolean = true,
    /** Сколько объектов этого типа показывать (первые N по стабильной сортировке id). */
    val count: Int = Int.MAX_VALUE,
    val trajectoryMode: TrajectoryMode = TrajectoryMode.SELECTED_ONLY,
    val tailLength: Int = DEFAULT_TAIL_LENGTH,
    val lineOpacity: Float = DEFAULT_LINE_OPACITY,
) {
    companion object {
        const val DEFAULT_TAIL_LENGTH: Int = 32
        const val DEFAULT_LINE_OPACITY: Float = 0.4f
    }
}

/** Настройки по умолчанию для каждого типа — независимый объект на каждый тип. */
val DEFAULT_SATELLITE_TYPE_SETTINGS: Map<SpaceObjectType, SatelliteTypeSettings> =
    SpaceObjectType.entries.associateWith { SatelliteTypeSettings() }

/** Порог периода (суток), в пределах которого орбита считается геостационарной (~0.997 сут). */
private const val GEO_PERIOD_LOW = 0.9
private const val GEO_PERIOD_HIGH = 1.1

/**
 * Определяет визуальный тип спутника по данным каталога (без изменения API): станции,
 * навигация и погода — из подкатегории; рои — по имени; геостационарный пояс — по периоду
 * обращения; всё остальное — «прочие спутники».
 */
fun SpaceObject.spaceObjectType(): SpaceObjectType {
    if (category != ObjectCategory.SATELLITE) return SpaceObjectType.OTHER_SAT
    return when (subcategory) {
        SatelliteSubcategory.STATION -> SpaceObjectType.STATION
        SatelliteSubcategory.NAVIGATION -> SpaceObjectType.GNSS
        SatelliteSubcategory.WEATHER -> SpaceObjectType.WEATHER
        else -> {
            val n = name.uppercase()
            when {
                n.contains("STARLINK") -> SpaceObjectType.STARLINK
                n.contains("ONEWEB") -> SpaceObjectType.ONEWEB
                isGeostationary() -> SpaceObjectType.GEO
                else -> SpaceObjectType.OTHER_SAT
            }
        }
    }
}

private fun SpaceObject.isGeostationary(): Boolean =
    (orbitalElements?.periodDays ?: 0.0) in GEO_PERIOD_LOW..GEO_PERIOD_HIGH

/**
 * Идентификаторы спутников, видимых на карте: каждый тип отбирает свои объекты независимо
 * (стабильная сортировка по id, первые [SatelliteTypeSettings.count]). Фокусный объект
 * добавляется всегда. Возвращаемый набор детерминирован — не «перемешивается» при смене
 * слайдера одного типа (другие типы не трогаются).
 */
fun visibleSatelliteIds(
    objects: List<SpaceObject>,
    satelliteTypes: Map<SpaceObjectType, SatelliteTypeSettings>,
    focusObjectId: String?,
): Set<String> {
    val out = HashSet<String>()
    for (type in SpaceObjectType.entries) {
        val s = satelliteTypes[type] ?: SatelliteTypeSettings()
        if (!s.visible) continue
        if (s.count <= 0) continue
        val ofType = objects
            .filter { it.category == ObjectCategory.SATELLITE && it.spaceObjectType() == type }
            .sortedBy { it.id }
        val n = minOf(ofType.size, s.count)
        for (i in 0 until n) out.add(ofType[i].id)
    }
    focusObjectId?.let { out.add(it) }
    return out
}
