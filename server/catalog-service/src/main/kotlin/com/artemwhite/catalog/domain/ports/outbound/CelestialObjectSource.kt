package com.artemwhite.catalog.domain.ports.outbound

import com.artemwhite.catalog.domain.models.CelestialCandidate

/**
 * Источник небесных объектов (JPL Horizons, NASA NeoWs, NASA Exoplanet Archive).
 * Возвращает полный набор кандидатов для одного источника; сетевые/HTTP ошибки
 * остаются зоной ответственности конкретного адаптера.
 */
fun interface CelestialObjectSource {
    fun fetch(): List<CelestialCandidate>
}
