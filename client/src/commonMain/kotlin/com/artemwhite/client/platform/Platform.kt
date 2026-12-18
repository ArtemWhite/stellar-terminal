package com.artemwhite.client.platform

import io.ktor.client.engine.HttpClientEngine

/** Host, на котором доступен backend. Desktop — localhost, Android-эмулятор — 10.0.2.2. */
expect val serverHost: String

/** Платформенный движок HTTP-клиента (CIO на Desktop, OkHttp на Android). */
expect fun createHttpEngine(): HttpClientEngine

/** Ключ NASA API (api.nasa.gov). На Desktop читается из gitignored `local.properties`; на Android — null. */
expect fun nasaApiKey(): String?

/**
 * Хранилище opaque-токена авторизации. Реализации платформенные:
 * SharedPreferences на Android, файл в user.home на Desktop.
 */
interface TokenStorage {
    fun save(token: String)
    fun load(): String?
    fun clear()
}
