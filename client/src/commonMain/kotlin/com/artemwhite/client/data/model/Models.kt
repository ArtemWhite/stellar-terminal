package com.artemwhite.client.data.model

import kotlinx.serialization.Serializable

// --- Перечисления (сериализуются по имени, совпадают с backend) ---

@Serializable
enum class ObjectCategory { SATELLITE, STAR, PLANET, MOON, ASTEROID, COMET, EXOPLANET, NEBULA, GALAXY }

@Serializable
enum class ObjectStatus { ACTIVE, INACTIVE, DECAYED, STALE }

@Serializable
enum class SatelliteSubcategory {
    NAVIGATION, COMMUNICATION, SCIENTIFIC, MILITARY, WEATHER, EARTH_OBSERVATION, STATION,
}

@Serializable
enum class SourceType { CELESTRAK, NASA_HORIZONS, NASA_NEOWS, NASA_EXOPLANET, NASA_SBDB, SIMBAD, MANUAL }

@Serializable
enum class Role { GUEST, REGISTERED, ADMIN }

// --- Обёртка пагинации (совпадает с backend PageResult<T>) ---

@Serializable
data class Page<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val total: Long,
)

// --- Catalog ---

/** Оскулирующие элементы орбиты (совпадают по именам полей с backend `OrbitalElements`). */
@Serializable
data class OrbitalElements(
    val semiMajorAxisAu: Double? = null,
    val eccentricity: Double? = null,
    val inclinationDeg: Double? = null,
    val nodeDeg: Double? = null,
    val argumentOfPeriapsisDeg: Double? = null,
    val meanAnomalyDeg: Double? = null,
    val periodDays: Double? = null,
)

@Serializable
data class SpaceObject(
    val id: String,
    val name: String,
    val category: ObjectCategory,
    val subcategory: SatelliteSubcategory? = null,
    val description: String,
    val sourceId: String,
    val sourceType: SourceType,
    val status: ObjectStatus,
    val createdAt: String,
    val updatedAt: String,
    val orbitalElements: OrbitalElements? = null,
    val parentObjectId: String? = null,
)

// --- Satellite ---

@Serializable
data class Position(
    val x: Double,
    val y: Double,
    val z: Double,
    val vx: Double,
    val vy: Double,
    val vz: Double,
)

@Serializable
data class PassPrediction(
    val objectId: String,
    val start: String,
    val end: String,
    val maxElevation: Double,
)

// --- Auth / User ---

@Serializable
data class User(
    val id: String,
    val nickname: String,
    val email: String,
    val role: Role,
    val createdAt: String,
)

@Serializable
data class AuthResponse(
    val user: User,
    val token: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class RegisterRequest(
    val nickname: String,
    val email: String,
    val password: String,
)

// --- Favorites ---

@Serializable
data class Favorite(
    val objectId: String,
    val name: String,
    val category: ObjectCategory,
    val addedAt: String,
)

@Serializable
data class AddFavoriteRequest(
    val objectId: String,
)
