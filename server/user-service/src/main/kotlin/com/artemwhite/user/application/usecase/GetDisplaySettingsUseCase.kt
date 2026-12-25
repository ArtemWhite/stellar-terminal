package com.artemwhite.user.application.usecase

import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.ports.outbound.Clock
import com.artemwhite.user.domain.ports.outbound.DisplaySettingsRepository
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class GetDisplaySettingsUseCase(
    private val settingsRepository: DisplaySettingsRepository,
    private val clock: Clock,
) {
    fun execute(userId: UUID): DisplaySettings =
        settingsRepository.findByUserId(userId)
            ?: DisplaySettings.defaults(UUID.randomUUID(), userId, clock.now())
}
