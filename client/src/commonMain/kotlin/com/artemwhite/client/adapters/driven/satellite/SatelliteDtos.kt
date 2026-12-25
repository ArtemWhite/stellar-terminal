package com.artemwhite.client.adapters.driven.satellite

import com.artemwhite.client.core.domain.model.PassPrediction
import com.artemwhite.client.core.domain.model.Position
import kotlinx.serialization.Serializable

/** Проводной DTO позиции спутника (satellite-service). */
@Serializable
data class PositionDto(
    val x: Double,
    val y: Double,
    val z: Double,
    val vx: Double,
    val vy: Double,
    val vz: Double,
)

/** Проводной DTO пролёта (satellite-service). */
@Serializable
data class PassPredictionDto(
    val objectId: String,
    val start: String,
    val end: String,
    val maxElevation: Double,
)

fun PositionDto.toDomain(): Position = Position(x = x, y = y, z = z, vx = vx, vy = vy, vz = vz)

fun PassPredictionDto.toDomain(): PassPrediction = PassPrediction(
    objectId = objectId,
    start = start,
    end = end,
    maxElevation = maxElevation,
)


fun Position.toDto(): PositionDto = PositionDto(x = x, y = y, z = z, vx = vx, vy = vy, vz = vz)

fun PassPrediction.toDto(): PassPredictionDto =
    PassPredictionDto(objectId = objectId, start = start, end = end, maxElevation = maxElevation)
