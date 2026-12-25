package com.artemwhite.user.domain.models

import com.artemwhite.shared.model.enums.ObjectCategory
import com.artemwhite.shared.model.enums.ObjectStatus
import java.time.Instant
import java.util.UUID

/**
 * Персональные настройки отображения карты космоса пользователя.
 *
 * Хранится целиком как JSON-документ; отсутствующие при записи поля
 * заполняются значениями по умолчанию из [DEFAULT_TRAJECTORY_TYPES],
 * [DEFAULT_TRAJECTORY_COUNT], [DEFAULT_OBJECT_PERCENTS], [DEFAULT_FILTER_CATEGORIES]
 * и [DEFAULT_FILTER_STATUS].
 */
class DisplaySettings(
    val id: UUID,
    val userId: UUID,
    trajectoryTypes: Set<TrajectoryType>,
    trajectoryCount: Int,
    objectPercents: Map<TrajectoryType, Int>,
    filterCategories: Set<ObjectCategory>,
    filterStatus: ObjectStatus?,
    updatedAt: Instant,
) {
    var trajectoryTypes: Set<TrajectoryType> = trajectoryTypes
        private set

    var trajectoryCount: Int = trajectoryCount
        private set

    var objectPercents: Map<TrajectoryType, Int> = objectPercents
        private set

    var filterCategories: Set<ObjectCategory> = filterCategories
        private set

    var filterStatus: ObjectStatus? = filterStatus
        private set

    var updatedAt: Instant = updatedAt
        private set

    init {
        validate(trajectoryCount, objectPercents)
    }

    fun replace(
        trajectoryTypes: Set<TrajectoryType>,
        trajectoryCount: Int,
        objectPercents: Map<TrajectoryType, Int>,
        filterCategories: Set<ObjectCategory>,
        filterStatus: ObjectStatus?,
        now: Instant,
    ) {
        validate(trajectoryCount, objectPercents)
        this.trajectoryTypes = trajectoryTypes
        this.trajectoryCount = trajectoryCount
        this.objectPercents = objectPercents
        this.filterCategories = filterCategories
        this.filterStatus = filterStatus
        this.updatedAt = now
    }

    private fun validate(
        trajectoryCount: Int,
        objectPercents: Map<TrajectoryType, Int>,
    ) {
        require(trajectoryCount >= 0) { "trajectoryCount must be non-negative, got $trajectoryCount" }
        require(objectPercents.keys.all { it in ALLOWED_PERCENT_TYPES }) {
            "objectPercents keys must be one of ${ALLOWED_PERCENT_TYPES.joinToString()}"
        }
        require(objectPercents.values.all { it in 0..100 }) {
            "objectPercents values must be within 0..100"
        }
    }

    companion object {
        val DEFAULT_TRAJECTORY_TYPES: Set<TrajectoryType> =
            setOf(TrajectoryType.PLANET, TrajectoryType.ASTEROID, TrajectoryType.COMET)

        const val DEFAULT_TRAJECTORY_COUNT: Int = 60

        val DEFAULT_OBJECT_PERCENTS: Map<TrajectoryType, Int> =
            mapOf(
                TrajectoryType.ASTEROID to 100,
                TrajectoryType.COMET to 100,
                TrajectoryType.MOON to 100,
                TrajectoryType.SATELLITE to 100,
            )

        val DEFAULT_FILTER_CATEGORIES: Set<ObjectCategory> = emptySet()

        val DEFAULT_FILTER_STATUS: ObjectStatus? = null

        private val ALLOWED_PERCENT_TYPES: Set<TrajectoryType> =
            setOf(
                TrajectoryType.ASTEROID,
                TrajectoryType.COMET,
                TrajectoryType.MOON,
                TrajectoryType.SATELLITE,
            )

        fun create(
            id: UUID,
            userId: UUID,
            trajectoryTypes: Set<TrajectoryType>,
            trajectoryCount: Int,
            objectPercents: Map<TrajectoryType, Int>,
            filterCategories: Set<ObjectCategory>,
            filterStatus: ObjectStatus?,
            now: Instant,
        ): DisplaySettings =
            DisplaySettings(
                id = id,
                userId = userId,
                trajectoryTypes = trajectoryTypes,
                trajectoryCount = trajectoryCount,
                objectPercents = objectPercents,
                filterCategories = filterCategories,
                filterStatus = filterStatus,
                updatedAt = now,
            )

        fun defaults(
            id: UUID,
            userId: UUID,
            now: Instant,
        ): DisplaySettings =
            create(
                id = id,
                userId = userId,
                trajectoryTypes = DEFAULT_TRAJECTORY_TYPES,
                trajectoryCount = DEFAULT_TRAJECTORY_COUNT,
                objectPercents = DEFAULT_OBJECT_PERCENTS,
                filterCategories = DEFAULT_FILTER_CATEGORIES,
                filterStatus = DEFAULT_FILTER_STATUS,
                now = now,
            )
    }
}
