package com.artemwhite.client.core.application.port

import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.domain.settings.MapSettings

/** Исходящий порт персональных настроек отображения (user-service). */
interface SettingsGateway {
    suspend fun get(userId: String): ApiResult<MapSettings>
    suspend fun put(userId: String, settings: MapSettings): ApiResult<MapSettings>
}
