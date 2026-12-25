package com.artemwhite.client.adapters.driving.ui.common

import androidx.compose.ui.graphics.Color
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.adapters.driving.ui.theme.EvaBlue
import com.artemwhite.client.adapters.driving.ui.theme.EvaBrown
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.EvaPrimary
import com.artemwhite.client.adapters.driving.ui.theme.EvaPrimaryDim
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary
import com.artemwhite.client.adapters.driving.ui.theme.EvaTextDim
import com.artemwhite.client.adapters.driving.ui.theme.EvaViolet
import com.artemwhite.client.adapters.driving.ui.theme.SentryNebula
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.adapters.driving.ui.theme.TypeStation
import com.artemwhite.client.adapters.driving.ui.theme.TypeStarlink
import com.artemwhite.client.adapters.driving.ui.theme.TypeOneweb
import com.artemwhite.client.adapters.driving.ui.theme.TypeGnss
import com.artemwhite.client.adapters.driving.ui.theme.TypeWeather
import com.artemwhite.client.adapters.driving.ui.theme.TypeGeo
import com.artemwhite.client.adapters.driving.ui.theme.TypeOtherSat

/** Цвет для категории объекта (палитра SENTRY). */
fun ObjectCategory.color(): Color = when (this) {
    ObjectCategory.SATELLITE -> EvaViolet
    ObjectCategory.STAR -> EvaSecondary
    ObjectCategory.PLANET -> EvaPrimary
    ObjectCategory.MOON -> EvaBlue
    ObjectCategory.ASTEROID -> EvaBrown
    ObjectCategory.COMET -> EvaDanger
    ObjectCategory.EXOPLANET -> EvaPrimaryDim
    ObjectCategory.NEBULA -> SentryNebula
    ObjectCategory.GALAXY -> EvaPrimaryDim
}

/** Цвет для статуса объекта. */
fun ObjectStatus.color(): Color = when (this) {
    ObjectStatus.ACTIVE -> EvaPrimary
    ObjectStatus.INACTIVE -> EvaTextDim
    ObjectStatus.DECAYED -> EvaDanger
    ObjectStatus.STALE -> EvaSecondary
}

/** Русская подпись категории. */
fun ObjectCategory.label(): String = when (this) {
    ObjectCategory.SATELLITE -> "Спутник"
    ObjectCategory.STAR -> "Звезда"
    ObjectCategory.PLANET -> "Планета"
    ObjectCategory.MOON -> "Спутник планеты"
    ObjectCategory.ASTEROID -> "Астероид"
    ObjectCategory.COMET -> "Комета"
    ObjectCategory.EXOPLANET -> "Экзопланета"
    ObjectCategory.NEBULA -> "Туманность"
    ObjectCategory.GALAXY -> "Галактика"
}

/** Русская подпись статуса. */
fun ObjectStatus.label(): String = when (this) {
    ObjectStatus.ACTIVE -> "Активен"
    ObjectStatus.INACTIVE -> "Неактивен"
    ObjectStatus.DECAYED -> "Сошёл с орбиты"
    ObjectStatus.STALE -> "Данные устарели"
}

/** Русская подпись подкатегории спутника. */
fun SatelliteSubcategory.label(): String = when (this) {
    SatelliteSubcategory.NAVIGATION -> "Навигация"
    SatelliteSubcategory.COMMUNICATION -> "Связь"
    SatelliteSubcategory.SCIENTIFIC -> "Научный"
    SatelliteSubcategory.MILITARY -> "Военный"
    SatelliteSubcategory.WEATHER -> "Метеорология"
    SatelliteSubcategory.EARTH_OBSERVATION -> "ДЗЗ"
    SatelliteSubcategory.STATION -> "Станция"
}

/** Подпись объекта с учётом подкатегории: спутник-станция показывается как «Станция». */
fun ObjectCategory.displayLabel(subcategory: SatelliteSubcategory?): String =
    if (this == ObjectCategory.SATELLITE && subcategory != null) subcategory.label() else label()

/** Цвет визуального типа спутника (ORBITWATCH). */
fun SpaceObjectType.color(): Color = when (this) {
    SpaceObjectType.STATION -> TypeStation
    SpaceObjectType.STARLINK -> TypeStarlink
    SpaceObjectType.ONEWEB -> TypeOneweb
    SpaceObjectType.GNSS -> TypeGnss
    SpaceObjectType.WEATHER -> TypeWeather
    SpaceObjectType.GEO -> TypeGeo
    SpaceObjectType.OTHER_SAT -> TypeOtherSat
}

/** Русская подпись визуального типа спутника. */
fun SpaceObjectType.label(): String = when (this) {
    SpaceObjectType.STATION -> "Станции"
    SpaceObjectType.STARLINK -> "Starlink"
    SpaceObjectType.ONEWEB -> "OneWeb"
    SpaceObjectType.GNSS -> "GNSS"
    SpaceObjectType.WEATHER -> "Метео"
    SpaceObjectType.GEO -> "GEO"
    SpaceObjectType.OTHER_SAT -> "Прочие"
}

/** Глиф-силуэт маркера типа (различимость без цвета). */
fun SpaceObjectType.glyph(): String = when (this) {
    SpaceObjectType.STATION -> "◆"
    SpaceObjectType.STARLINK -> "•"
    SpaceObjectType.ONEWEB -> "▪"
    SpaceObjectType.GNSS -> "▲"
    SpaceObjectType.WEATHER -> "○"
    SpaceObjectType.GEO -> "□"
    SpaceObjectType.OTHER_SAT -> "·"
}
