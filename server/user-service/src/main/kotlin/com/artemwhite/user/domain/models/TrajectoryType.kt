package com.artemwhite.user.domain.models

/**
 * Типы тел, для которых клиент может строить траектории на карте космоса.
 */
enum class TrajectoryType {
    PLANET,
    ASTEROID,
    COMET,
    SATELLITE,
    MOON,
}
