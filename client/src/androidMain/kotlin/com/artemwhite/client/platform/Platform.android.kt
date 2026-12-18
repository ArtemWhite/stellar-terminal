package com.artemwhite.client.platform

import android.content.Context
import android.content.SharedPreferences
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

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

/** На Android ключ NASA не подключается из `local.properties` — возвращаем null. */
actual fun nasaApiKey(): String? = null
