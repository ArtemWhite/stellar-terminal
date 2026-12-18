package com.artemwhite.client.ui.navigation

/** Маршруты навигации. */
object Routes {
    const val CATALOG = "catalog"
    const val DETAIL = "detail/{objectId}"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FAVORITES = "favorites"
    const val MAP = "map"
    const val MAP_AT = "map/{objectId}"

    const val ARG_OBJECT_ID = "objectId"

    fun detail(objectId: String) = "detail/$objectId"
    fun map(objectId: String) = "map/$objectId"
}
