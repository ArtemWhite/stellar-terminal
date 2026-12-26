package com.artemwhite.client.adapters.driving.ui.navigation

/** Маршруты навигации. */
object Routes {
    const val CATALOG = "catalog"
    const val DETAIL = "detail/{objectId}"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FAVORITES = "favorites"
    const val MAP = "map"
    const val MAP_AT = "map/{objectId}"
    // Локальная карта Земли. Отдельный первый сегмент, чтобы не конфликтовать с динамическим
    // маршрутом «map/{objectId}» (там «map/earth» распознался бы как objectId = «earth»).
    const val LOCAL_EARTH = "local_earth"
    // Полноэкранный 3D-просмотрщик объекта (§7/§8).
    const val VIEWER = "viewer/{objectId}"

    const val ARG_OBJECT_ID = "objectId"

    fun detail(objectId: String) = "detail/$objectId"
    fun map(objectId: String) = "map/$objectId"
    fun viewer(objectId: String) = "viewer/$objectId"
}
