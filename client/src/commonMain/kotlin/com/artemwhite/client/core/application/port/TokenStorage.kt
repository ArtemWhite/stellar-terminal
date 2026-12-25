package com.artemwhite.client.core.application.port

/** Хранилище opaque-токена авторизации. Реализации платформенные: SharedPreferences на Android, файл в user.home на Desktop. */
interface TokenStorage {
    fun save(token: String)
    fun load(): String?
    fun clear()
}

/** Хранилище персональных настроек отображения карты (JSON-снимок). Реализации платформенные, по образцу [TokenStorage]. */
interface SettingsStorage {
    fun save(json: String)
    fun load(): String?
    fun clear()
}
