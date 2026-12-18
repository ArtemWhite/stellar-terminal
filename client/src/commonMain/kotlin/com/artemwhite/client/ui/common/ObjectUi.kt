package com.artemwhite.client.ui.common

import androidx.compose.ui.graphics.Color
import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.ObjectStatus
import com.artemwhite.client.data.model.SatelliteSubcategory
import com.artemwhite.client.ui.theme.EvaBlue
import com.artemwhite.client.ui.theme.EvaBrown
import com.artemwhite.client.ui.theme.EvaDanger
import com.artemwhite.client.ui.theme.EvaPrimary
import com.artemwhite.client.ui.theme.EvaPrimaryDim
import com.artemwhite.client.ui.theme.EvaSecondary
import com.artemwhite.client.ui.theme.EvaTextDim
import com.artemwhite.client.ui.theme.EvaViolet
import com.artemwhite.client.ui.theme.SentryNebula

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
