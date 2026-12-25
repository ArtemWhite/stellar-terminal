package com.artemwhite.user.adapter.inbound.web.mappers

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.user.adapter.inbound.web.dto.SettingsRequest
import com.artemwhite.user.adapter.inbound.web.dto.SettingsResponse
import com.artemwhite.user.application.command.SaveDisplaySettingsCommand
import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.models.TrajectoryType
import java.util.UUID

fun SettingsRequest.toCommand(userId: UUID): SaveDisplaySettingsCommand =
    SaveDisplaySettingsCommand(
        userId = userId,
        trajectoryTypes = trajectoryTypes?.map { it.toTrajectoryType() }?.toSet(),
        trajectoryCount = trajectoryCount,
        objectPercents = objectPercents?.mapKeys { it.key.toTrajectoryType() },
        filterCategories = filterCategories?.map { it.toObjectCategory() }?.toSet(),
        filterStatus = filterStatus?.let { it.toObjectStatus() },
    )

fun DisplaySettings.toResponse(): SettingsResponse =
    SettingsResponse(
        trajectoryTypes = trajectoryTypes.map { it.name },
        trajectoryCount = trajectoryCount,
        objectPercents = objectPercents.mapKeys { it.key.name },
        filterCategories = filterCategories.map { it.name },
        filterStatus = filterStatus?.name,
    )

private fun String.toTrajectoryType(): TrajectoryType =
    TrajectoryType.entries.firstOrNull { it.name == this }
        ?: throw IllegalArgumentException("Unknown trajectory type: $this")

private fun String.toObjectCategory(): ObjectCategory =
    ObjectCategory.entries.firstOrNull { it.name == this }
        ?: throw IllegalArgumentException("Unknown object category: $this")

private fun String.toObjectStatus(): ObjectStatus =
    ObjectStatus.entries.firstOrNull { it.name == this }
        ?: throw IllegalArgumentException("Unknown object status: $this")
