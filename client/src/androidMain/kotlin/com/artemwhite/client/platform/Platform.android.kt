package com.artemwhite.client.platform

import android.content.Context
import android.content.SharedPreferences
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import com.artemwhite.client.core.application.port.SettingsStorage
import com.artemwhite.client.core.application.port.TokenStorage

// Android-эмулятор обращается к host-машине через 10.0.2.2.
actual val serverHost: String = "10.0.2.2"

actual fun createHttpEngine(): HttpClientEngine = OkHttp.create()

/** Хранит opaque-токен в SharedPreferences. */
class SharedPreferencesTokenStorage(context: Context) : TokenStorage {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("orbitwatch", Context.MODE_PRIVATE)

    override fun save(token: String) {
        prefs.edit().putString("token", token).apply()
    }

    override fun load(): String? = prefs.getString("token", null)

    override fun clear() {
        prefs.edit().remove("token").apply()
    }
}

/** Хранит персональные настройки отображения (JSON) в SharedPreferences. */
class SharedPreferencesSettingsStorage(context: Context) : SettingsStorage {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("orbitwatch", Context.MODE_PRIVATE)

    override fun save(json: String) {
        prefs.edit().putString("map_settings", json).apply()
    }

    override fun load(): String? = prefs.getString("map_settings", null)

    override fun clear() {
        prefs.edit().remove("map_settings").apply()
    }
}

/** На Android ключ NASA не подключается из `local.properties` — возвращаем null. */
actual fun nasaApiKey(): String? = null
