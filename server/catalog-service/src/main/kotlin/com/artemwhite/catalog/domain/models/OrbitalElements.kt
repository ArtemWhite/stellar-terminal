package com.artemwhite.catalog.domain.models

/**
 * Оскулирующие орбитальные элементы тела. Большая полуось — а.е., углы — градусы,
 * период — сутки. Все поля nullable: разные источники отдают неполные наборы.
 *
 * Для спутников планет (категория MOON) элементы планетоцентрические — они описывают
 * орбиту вокруг родителя, а не вокруг Солнца; [SpaceObject.parentObjectId] указывает
 * родительскую планету.
 */
data class OrbitalElements(
    val semiMajorAxisAu: Double?,
    val eccentricity: Double?,
    val inclinationDeg: Double?,
    val nodeDeg: Double?,
    val argumentOfPeriapsisDeg: Double?,
    val meanAnomalyDeg: Double?,
    val periodDays: Double?,
)
