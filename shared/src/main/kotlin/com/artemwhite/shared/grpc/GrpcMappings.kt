package com.artemwhite.shared.grpc

import java.util.UUID
import com.artemwhite.shared.model.enums.ObjectCategory as ModelObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus as ModelObjectStatus

fun ModelObjectStatus.toGrpc(): ObjectStatus =
    when (this) {
        ModelObjectStatus.ACTIVE -> ObjectStatus.OBJECT_STATUS_ACTIVE
        ModelObjectStatus.INACTIVE -> ObjectStatus.OBJECT_STATUS_INACTIVE
        ModelObjectStatus.DECAYED -> ObjectStatus.OBJECT_STATUS_DECAYED
        ModelObjectStatus.STALE -> ObjectStatus.OBJECT_STATUS_STALE
    }

fun ObjectStatus.toDomain(): ModelObjectStatus =
    when (this) {
        ObjectStatus.OBJECT_STATUS_ACTIVE -> ModelObjectStatus.ACTIVE
        ObjectStatus.OBJECT_STATUS_INACTIVE -> ModelObjectStatus.INACTIVE
        ObjectStatus.OBJECT_STATUS_DECAYED -> ModelObjectStatus.DECAYED
        ObjectStatus.OBJECT_STATUS_STALE -> ModelObjectStatus.STALE
        ObjectStatus.OBJECT_STATUS_UNSPECIFIED, ObjectStatus.UNRECOGNIZED -> ModelObjectStatus.ACTIVE
    }

fun ModelObjectCategory.toGrpc(): ObjectCategory =
    when (this) {
        ModelObjectCategory.SATELLITE -> ObjectCategory.OBJECT_CATEGORY_SATELLITE
        ModelObjectCategory.STAR -> ObjectCategory.OBJECT_CATEGORY_STAR
        ModelObjectCategory.PLANET -> ObjectCategory.OBJECT_CATEGORY_PLANET
        ModelObjectCategory.NEBULA -> ObjectCategory.OBJECT_CATEGORY_NEBULA
        ModelObjectCategory.GALAXY -> ObjectCategory.OBJECT_CATEGORY_GALAXY
        ModelObjectCategory.MOON -> ObjectCategory.OBJECT_CATEGORY_MOON
        ModelObjectCategory.ASTEROID -> ObjectCategory.OBJECT_CATEGORY_ASTEROID
        ModelObjectCategory.COMET -> ObjectCategory.OBJECT_CATEGORY_COMET
        ModelObjectCategory.EXOPLANET -> ObjectCategory.OBJECT_CATEGORY_EXOPLANET
    }

fun ObjectCategory.toDomain(): ModelObjectCategory =
    when (this) {
        ObjectCategory.OBJECT_CATEGORY_SATELLITE -> ModelObjectCategory.SATELLITE
        ObjectCategory.OBJECT_CATEGORY_STAR -> ModelObjectCategory.STAR
        ObjectCategory.OBJECT_CATEGORY_PLANET -> ModelObjectCategory.PLANET
        ObjectCategory.OBJECT_CATEGORY_NEBULA -> ModelObjectCategory.NEBULA
        ObjectCategory.OBJECT_CATEGORY_GALAXY -> ModelObjectCategory.GALAXY
        ObjectCategory.OBJECT_CATEGORY_MOON -> ModelObjectCategory.MOON
        ObjectCategory.OBJECT_CATEGORY_ASTEROID -> ModelObjectCategory.ASTEROID
        ObjectCategory.OBJECT_CATEGORY_COMET -> ModelObjectCategory.COMET
        ObjectCategory.OBJECT_CATEGORY_EXOPLANET -> ModelObjectCategory.EXOPLANET
        ObjectCategory.OBJECT_CATEGORY_UNSPECIFIED, ObjectCategory.UNRECOGNIZED -> ModelObjectCategory.SATELLITE
    }

fun ObjectRef.toDomain(): com.artemwhite.shared.model.ObjectRef =
    com.artemwhite.shared.model.ObjectRef(
        objectId = UUID.fromString(objectId),
        name = name,
        category = category.toDomain(),
    )
