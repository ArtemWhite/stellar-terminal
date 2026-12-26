package com.artemwhite.client.core.domain.navigation

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.SpaceObject

/**
 * Чистая маршрутизация «источник + объект → экран» (блок 4, §8). Не зависит от Compose,
 * не знает про NavHost: driving-адаптер переводит возвращённый [ObjectScreen] в конкретный
 * маршрут. Земля определяется по стабильному id ([EARTH_SOURCE_ID]), а не по имени строкой.
 */

/** Стабильный идентификатор Земли: планета из эфемерид HORIZONS (не «Земля»/«Earth»). */
const val EARTH_SOURCE_ID = "HORIZONS:399"

/** Откуда инициирован переход к объекту. */
enum class OpenSource {
    CATALOG,     // клик в каталоге
    FAVORITES,   // клик в избранном
    SEARCH,      // клик в результатах поиска
    OBJECT_PAGE, // кнопка «Подробнее» на странице объекта
    MAP,         // клик по объекту на общей карте
    OPEN_ON_MAP, // кнопка «ОТКРЫТЬ НА ОБЩЕЙ КАРТЕ»
}

/** Куда ведёт переход. */
enum class ObjectScreen {
    OBJECT_DETAIL,     // страница объекта со встроенным 3D-просмотрщиком
    LOCAL_EARTH,       // локальная карта Земли
    FULLSCREEN_VIEWER, // отдельный полноэкранный 3D-экран
    GLOBAL_MAP,        // общая карта, сфокусированная на объекте
    MAP_CARD,          // остаться на общей карте (карточка объекта, без навигации)
}

/** Является ли объект Землёй (по стабильному id, не по имени). */
fun isEarth(obj: SpaceObject): Boolean =
    obj.category == ObjectCategory.PLANET && obj.sourceId == EARTH_SOURCE_ID

/**
 * Есть ли у объекта позиция на общей карте. Чистое глубокое поле (экзопланеты, туманности,
 * галактики) имеет только процедурную точку без орбиты — кнопка «ОТКРЫТЬ НА ОБЩЕЙ КАРТЕ»
 * для них не осмысленна.
 */
fun canOpenOnMap(obj: SpaceObject): Boolean = obj.category in setOf(
    ObjectCategory.SATELLITE,
    ObjectCategory.PLANET,
    ObjectCategory.MOON,
    ObjectCategory.ASTEROID,
    ObjectCategory.COMET,
    ObjectCategory.STAR,
)

/**
 * Чистая маршрутизация по таблице §8. Земля из любого источника-списка ведёт сразу на
 * локальную карту; «Подробнее» со страницы объекта — на полноэкранный 3D-экран; клик по
 * объекту на общей карте — на карточку (без навигации); «ОТКРЫТЬ НА ОБЩЕЙ КАРТЕ» — на общую
 * карту с фокусом на объекте.
 */
fun navigateToObject(source: OpenSource, obj: SpaceObject): ObjectScreen = when (source) {
    OpenSource.CATALOG, OpenSource.FAVORITES, OpenSource.SEARCH ->
        if (isEarth(obj)) ObjectScreen.LOCAL_EARTH else ObjectScreen.OBJECT_DETAIL
    OpenSource.OBJECT_PAGE ->
        if (isEarth(obj)) ObjectScreen.LOCAL_EARTH else ObjectScreen.FULLSCREEN_VIEWER
    OpenSource.MAP ->
        if (isEarth(obj)) ObjectScreen.LOCAL_EARTH else ObjectScreen.MAP_CARD
    OpenSource.OPEN_ON_MAP -> ObjectScreen.GLOBAL_MAP
}
