package com.artemwhite.client.adapters.driving.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Характеризационные тесты состояния дождя «Матрица» (без Compose): пул столбцов,
 * кламп активного числа, продвижение «головы» и сброс при падении за низ экрана.
 */
class MatrixBackdropTest {

    @Test
    fun rainStartsAtTargetColumns() {
        val rain = MatrixRain(MATRIX_COLUMNS_TARGET)
        assertEquals(MATRIX_COLUMNS_TARGET, rain.activeColumns)
        assertEquals(MATRIX_COLUMNS_TARGET, rain.columns.size)
    }

    @Test
    fun activeColumnsClampedToRange() {
        val rain = MatrixRain(MATRIX_COLUMNS_TARGET)
        rain.setActiveColumns(0)
        assertEquals(MATRIX_COLUMNS_MIN, rain.activeColumns)
        rain.setActiveColumns(MATRIX_COLUMNS_TARGET + 100)
        assertEquals(MATRIX_COLUMNS_TARGET, rain.activeColumns)
        rain.setActiveColumns(MATRIX_COLUMNS_MIN + 4)
        assertEquals(MATRIX_COLUMNS_MIN + 4, rain.activeColumns)
    }

    @Test
    fun columnAdvanceMovesHeadDownBySpeedTimesDt() {
        val col = RainColumn(3)
        val before = col.y
        val speed = col.speed
        col.advance(dt = 0.05f, boost = 2f)
        assertEquals(before + speed * 0.05f * 2f, col.y, absoluteTolerance = 1e-6f)
    }

    @Test
    fun columnWrapsAfterFallingPastBottom() {
        val col = RainColumn(3)
        col.y = 1.39f
        col.advance(dt = 0.1f, boost = 1f)
        // 1.39 + speed*0.1 > 1.4 → сброс к отрицательной позиции выше экрана.
        assertTrue(col.y < 0f)
    }

    @Test
    fun columnsAreDeterministicPerIndex() {
        val a = RainColumn(7)
        val b = RainColumn(7)
        assertEquals(a.y, b.y)
        assertEquals(a.speed, b.speed)
        assertEquals(a.tailLen, b.tailLen)
        assertEquals(a.seed, b.seed)
    }

    @Test
    fun advanceOverAllColumnsKeepsHeadsWithinBounds() {
        val rain = MatrixRain(MATRIX_COLUMNS_TARGET)
        repeat(100) { rain.advance(0.016f, 1f) }
        for (c in rain.columns) assertTrue(c.y <= 1.4f + 1e-3f, "head exceeded wrap threshold")
    }
}
