package com.artemwhite.user.application.usecase

import com.artemwhite.user.application.command.SaveDisplaySettingsCommand
import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.ports.outbound.Clock
import com.artemwhite.user.domain.ports.outbound.DisplaySettingsRepository
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class SaveDisplaySettingsUseCase(
    private val settingsRepository: DisplaySettingsRepository,
    private val clock: Clock,
) {
    fun execute(command: SaveDisplaySettingsCommand): DisplaySettings {
        val existing = settingsRepository.findByUserId(command.userId)

        val trajectoryTypes = command.trajectoryTypes ?: DisplaySettings.DEFAULT_TRAJECTORY_TYPES
        val trajectoryCount = command.trajectoryCount ?: DisplaySettings.DEFAULT_TRAJECTORY_COUNT
        val objectPercents = command.objectPercents ?: DisplaySettings.DEFAULT_OBJECT_PERCENTS
        val filterCategories = command.filterCategories ?: DisplaySettings.DEFAULT_FILTER_CATEGORIES
        val filterStatus = command.filterStatus

        if (existing == null) {
            return settingsRepository.save(
                DisplaySettings.create(
                    id = UUID.randomUUID(),
                    userId = command.userId,
                    trajectoryTypes = trajectoryTypes,
                    trajectoryCount = trajectoryCount,
                    objectPercents = objectPercents,
                    filterCategories = filterCategories,
                    filterStatus = filterStatus,
                    now = clock.now(),
                ),
            )
        }

        existing.replace(
            trajectoryTypes = trajectoryTypes,
            trajectoryCount = trajectoryCount,
            objectPercents = objectPercents,
            filterCategories = filterCategories,
            filterStatus = filterStatus,
            now = clock.now(),
        )
        return settingsRepository.save(existing)
    }
}
