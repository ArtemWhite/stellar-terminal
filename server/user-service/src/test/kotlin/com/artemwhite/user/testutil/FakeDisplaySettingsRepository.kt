package com.artemwhite.user.testutil

import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.ports.outbound.DisplaySettingsRepository
import java.util.UUID

class FakeDisplaySettingsRepository : DisplaySettingsRepository {
    val store = LinkedHashMap<UUID, DisplaySettings>()

    override fun findByUserId(userId: UUID): DisplaySettings? = store.values.firstOrNull { it.userId == userId }

    override fun save(settings: DisplaySettings): DisplaySettings {
        store[settings.id] = settings
        return settings
    }
}
