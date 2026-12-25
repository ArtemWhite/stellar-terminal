package com.artemwhite.client.platform

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import java.io.File
import com.artemwhite.client.core.application.port.SettingsStorage
import com.artemwhite.client.core.application.port.TokenStorage

actual val serverHost: String = "localhost"

actual fun createHttpEngine(): HttpClientEngine = CIO.create()

/** Хранит opaque-токен в файле `~/.orbitwatch_token`. */
class FileTokenStorage : TokenStorage {
    private val file = File(System.getProperty("user.home"), ".orbitwatch_token")

    override fun save(token: String) {
        file.writeText(token)
    }

    override fun load(): String? =
        if (file.exists()) file.readText().trim().takeIf { it.isNotEmpty() } else null

    override fun clear() {
        if (file.exists()) file.delete()
    }
}

/** Хранит персональные настройки отображения (JSON) в файле `~/.orbitwatch_map_settings`. */
class FileSettingsStorage : SettingsStorage {
    private val file = File(System.getProperty("user.home"), ".orbitwatch_map_settings")

    override fun save(json: String) {
        file.writeText(json)
    }

    override fun load(): String? =
        if (file.exists()) file.readText().trim().takeIf { it.isNotEmpty() } else null

    override fun clear() {
        if (file.exists()) file.delete()
    }
}

/**
 * Читает ключ NASA из окружения или gitignored `local.properties` (ищет в CWD и
 * родительских каталогах, т.к. `./gradlew :run` может стартовать из `client/`).
 */
actual fun nasaApiKey(): String? {
    System.getenv("NASA_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    System.getProperty("nasa.api.key")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }

    var dir: File? = File(System.getProperty("user.dir"))
    repeat(4) {
        val candidate = File(dir, "local.properties")
        if (candidate.exists()) {
            candidate.readLines().firstNotNullOfOrNull { line ->
                if (line.startsWith("nasa.api.key=")) {
                    line.substringAfter('=').trim().takeIf { it.isNotEmpty() }
                } else null
            }?.let { return it }
        }
        dir = dir?.parentFile
    }
    return null
}
