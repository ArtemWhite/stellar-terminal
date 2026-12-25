package com.artemwhite.user.domain.ports.outbound

import com.artemwhite.user.domain.models.DisplaySettings
import java.util.UUID

interface DisplaySettingsRepository {
    fun findByUserId(userId: UUID): DisplaySettings?

    fun save(settings: DisplaySettings): DisplaySettings
}
