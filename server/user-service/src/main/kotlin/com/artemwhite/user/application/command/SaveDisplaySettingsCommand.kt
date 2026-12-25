package com.artemwhite.user.application.command

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.user.domain.models.TrajectoryType
import java.util.UUID

data class SaveDisplaySettingsCommand(
    val userId: UUID,
    val trajectoryTypes: Set<TrajectoryType>?,
    val trajectoryCount: Int?,
    val objectPercents: Map<TrajectoryType, Int>?,
    val filterCategories: Set<ObjectCategory>?,
    val filterStatus: ObjectStatus?,
)
