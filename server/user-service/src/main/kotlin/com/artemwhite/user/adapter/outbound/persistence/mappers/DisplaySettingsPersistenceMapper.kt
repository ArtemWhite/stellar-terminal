package com.artemwhite.user.adapter.outbound.persistence.mappers

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.user.adapter.outbound.persistence.entities.DisplaySettingsEntity
import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.models.TrajectoryType
import tools.jackson.databind.json.JsonMapper

fun DisplaySettingsEntity.toDomain(jsonMapper: JsonMapper): DisplaySettings {
    val map = jsonMapper.readValue(settings, Any::class.java) as? Map<*, *> ?: emptyMap<String, Any?>()

    val trajectoryTypes =
        (map["trajectoryTypes"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.map { TrajectoryType.valueOf(it) }
            ?.toSet()
            ?: DisplaySettings.DEFAULT_TRAJECTORY_TYPES

    val trajectoryCount = (map["trajectoryCount"] as? Number)?.toInt() ?: DisplaySettings.DEFAULT_TRAJECTORY_COUNT

    val objectPercents =
        (map["objectPercents"] as? Map<*, *>)
            ?.entries
            ?.associate { (key, value) -> TrajectoryType.valueOf(key as String) to (value as Number).toInt() }
            ?: DisplaySettings.DEFAULT_OBJECT_PERCENTS

    val filterCategories =
        (map["filterCategories"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.map { ObjectCategory.valueOf(it) }
            ?.toSet()
            ?: DisplaySettings.DEFAULT_FILTER_CATEGORIES

    val filterStatus = (map["filterStatus"] as? String)?.let { ObjectStatus.valueOf(it) }

    return DisplaySettings.create(
        id = id,
        userId = userId,
        trajectoryTypes = trajectoryTypes,
        trajectoryCount = trajectoryCount,
        objectPercents = objectPercents,
        filterCategories = filterCategories,
        filterStatus = filterStatus,
        now = updatedAt,
    )
}

fun DisplaySettings.toEntity(jsonMapper: JsonMapper): DisplaySettingsEntity {
    val map =
        linkedMapOf<String, Any?>(
            "trajectoryTypes" to trajectoryTypes.map { it.name },
            "trajectoryCount" to trajectoryCount,
            "objectPercents" to objectPercents.mapKeys { it.key.name },
            "filterCategories" to filterCategories.map { it.name },
            "filterStatus" to filterStatus?.name,
        )
    return DisplaySettingsEntity(
        id = id,
        userId = userId,
        settings = jsonMapper.writeValueAsString(map),
        updatedAt = updatedAt,
    )
}
