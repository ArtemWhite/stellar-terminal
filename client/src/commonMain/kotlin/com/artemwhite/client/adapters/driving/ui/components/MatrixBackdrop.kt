package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.adapters.driving.ui.theme.GitSAmber
import com.artemwhite.client.adapters.driving.ui.theme.GitSBg
import com.artemwhite.client.adapters.driving.ui.theme.GitSBgDeep
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.GitSGreen
import com.artemwhite.client.adapters.driving.ui.theme.GitSRed
import com.artemwhite.client.adapters.driving.ui.theme.GitSViolet
import com.artemwhite.client.core.domain.settings.BackgroundEffects
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Динамический фон «Матрица» локальной карты Земли: голографические планеты, цифровой
 * дождь (предрендеренный атлас глифов, без drawText в кадре), глитчи, сканлайны, виньетка
 * и перспективная сетка. Уровень управляется [BackgroundEffects].
 *
 * Дождь не рисует текст посимвольно: один раз строится [GlyphAtlas] (сетка глифов в
 * [ImageBitmap]), и каждый столбец рисует глифы вызовом drawImage(src = ячейка атласа).
 */

/** Целевое число столбцов дождя (FULL). */
internal const val MATRIX_COLUMNS_TARGET = 48

/** Минимальное число столбцов дождя, до которого режем кадр при перегрузке. */
internal const val MATRIX_COLUMNS_MIN = 16

/** Порог скользящего среднего кадра (с), выше которого дождь урезается. */
internal const val MATRIX_FRAME_BUDGET_OVER = 0.040f

/** Порог (с), ниже которого дождь наращивается до цели. */
internal const val MATRIX_FRAME_BUDGET_UNDER = 0.026f

/** Ширина/высота ячейки глифа в атласе (px). */
private const val GLYPH_CELL_W = 16
private const val GLYPH_CELL_H = 20

private const val GLYPH_KATAKANA = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲン"
private const val GLYPH_DIGITS = "0123456789"
private const val GLYPH_HEX = "ABCDEF"
private const val GLYPH_CHARSET = GLYPH_KATAKANA + GLYPH_DIGITS + GLYPH_HEX

/** Предрендеренный атлас глифов: сетка символов в одном [ImageBitmap]. */
class GlyphAtlas(
    val bitmap: ImageBitmap,
    val cols: Int,
    val rows: Int,
    val cellW: Int,
    val cellH: Int,
    val glyphCount: Int,
)

/** Однократно рисует все глифы набора в offscreen-[ImageBitmap] (сетка 16×N). */
internal fun buildGlyphAtlas(textMeasurer: TextMeasurer, style: TextStyle): GlyphAtlas {
    val chars = GLYPH_CHARSET
    val cols = 16
    val rows = (chars.length + cols - 1) / cols
    val bitmap = ImageBitmap(cols * GLYPH_CELL_W, rows * GLYPH_CELL_H)
    val canvas = Canvas(bitmap)
    val glyphStyle = style.copy(fontSize = 14.sp, color = GitSGreen)
    // CanvasDrawScope превращает низкоуровневый Canvas(ImageBitmap) в DrawScope,
    // чтобы можно было рисовать текст через drawText один раз (не в кадре).
    val drawScope = CanvasDrawScope()
    drawScope.draw(
        density = Density(1f),
        layoutDirection = LayoutDirection.Ltr,
        canvas = canvas,
        size = Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
    ) {
        chars.forEachIndexed { i, ch ->
            val gx = (i % cols) * GLYPH_CELL_W
            val gy = (i / cols) * GLYPH_CELL_H
            drawText(textMeasurer, ch.toString(), topLeft = Offset(gx.toFloat(), gy.toFloat()), style = glyphStyle)
        }
    }
    return GlyphAtlas(bitmap, cols, rows, GLYPH_CELL_W, GLYPH_CELL_H, chars.length)
}

/** Один столбец дождя: позиция «головы», скорость, длина хвоста, seed выбора глифов. */
class RainColumn(val index: Int) {
    /** Норм. позиция головы (доля высоты); отрицательная — ещё выше экрана. */
    var y = 0f

    /** Скорость падения (долей высоты в секунду). */
    var speed = 0f

    /** Длина хвоста в ячейках. */
    var tailLen = 8

    /** Seed детерминированного выбора глифов/обновления. */
    var seed = 0

    init {
        val r = Random(index * 31 + 7)
        y = -r.nextFloat() * 0.5f - 0.02f * index
        speed = 0.22f + r.nextFloat() * 0.33f
        tailLen = 6 + r.nextInt(9)
        seed = r.nextInt()
    }

    fun advance(dt: Float, boost: Float) {
        y += speed * dt * boost
        if (y > 1.4f) {
            val r = Random(seed xor index)
            y = -0.02f * tailLen - r.nextFloat() * 0.4f
            speed = 0.22f + r.nextFloat() * 0.33f
            seed = r.nextInt()
        }
    }
}

/** Состояние дождя: фиксированный пул столбцов, активное число режется при перегрузке кадра. */
class MatrixRain(targetColumns: Int) {
    val columns = Array(targetColumns) { RainColumn(it) }

    var activeColumns = targetColumns
        private set

    fun setActiveColumns(n: Int) {
        activeColumns = n.coerceIn(MATRIX_COLUMNS_MIN, columns.size)
    }

    /** Продвигает ВСЕ столбцы (активные рисуются; остальные «доспевают» к наращиванию). */
    fun advance(dt: Float, boost: Float) {
        for (c in columns) c.advance(dt, boost)
    }
}

/** Детерминированный джиттер столбца для равномерного, но неровного растра. */
private fun columnJitter(index: Int): Float {
    var h = index * 0x7F4A7C15 + 0x51ED2705
    h = h xor (h ushr 16)
    h = h * 0x5BD1E995
    h = h xor (h ushr 13)
    return (h and 0xFFFF) / 65535f
}

/** Детерминированный глиф ячейки (seed, строка) — без per-frame Random-объектов. */
private fun cellGlyph(seed: Int, row: Int, glyphCount: Int): Int {
    var h = seed * 31 + row
    h = h xor (h ushr 16)
    h = h * 0x7F4A7C15
    h = h xor (h ushr 13)
    h = h * 0x5BD1E995
    h = h xor (h ushr 15)
    return (h and Int.MAX_VALUE) % glyphCount
}

/**
 * Рисует фон локальной карты Земли. Первый слой [drawSpaceMap] при showAllSatellites:
 * базовый градиент + сетка + виньетка всегда; при LOW — перспективная сетка, сканлайны,
 * тусклые планеты и дождь; при FULL добавляются полные планеты и глитчи.
 */
internal fun DrawScope.drawMatrixBackdrop(
    bgTime: Float,
    effects: BackgroundEffects,
    atlas: GlyphAtlas,
    rain: MatrixRain,
) {
    // Базовый градиент «ночной мегаполис» (заменяет звёздную пыль глобальной карты).
    drawRect(Brush.verticalGradient(listOf(GitSBg, GitSBgDeep)))

    // Едва заметная сетка (всегда, как на глобальной карте).
    drawMatrixGrid()

    val dynamic = effects != BackgroundEffects.OFF
    if (dynamic) {
        drawPerspectiveGrid()
        val planetDim = if (effects == BackgroundEffects.LOW) 0.55f else 1f
        drawHoloPlanets(bgTime, planetDim)
        drawRain(atlas, rain)
    }
    if (effects == BackgroundEffects.FULL) {
        drawGlitches(bgTime)
    }
    if (dynamic) {
        drawScanlines()
    }

    // Виньетка поверх всего.
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = max(size.width, size.height) * 0.7f,
        ),
    )
}

private fun DrawScope.drawMatrixGrid() {
    val step = 44.dp.toPx()
    val color = GitSCyan.copy(alpha = 0.04f)
    var x = 0f
    while (x < size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = 0f
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
}

private fun DrawScope.drawScanlines() {
    val step = 4.dp.toPx()
    val color = Color.Black.copy(alpha = 0.12f)
    var y = 0f
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
}

/** Перспективная сетка «пол»: горизонт, расходящиеся лучи и горизонтали с нарастающим шагом. */
private fun DrawScope.drawPerspectiveGrid() {
    val horizon = size.height * 0.62f
    val color = GitSCyan.copy(alpha = 0.06f)
    drawLine(color, Offset(0f, horizon), Offset(size.width, horizon), 1f)
    val vx = size.width / 2f
    val n = 14
    for (i in 0..n) {
        drawLine(color, Offset(vx, horizon), Offset(size.width * (i / n.toFloat()), size.height), 1f)
    }
    var y = horizon
    var k = 1f
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), 1f)
        y += (size.height - horizon) * 0.02f * k
        k += 0.6f
    }
}

/** 4 дрейфующих голографических планеты (циан↔фиолет↔янтарь, вращающиеся кольца). */
private fun DrawScope.drawHoloPlanets(bgTime: Float, dim: Float) {
    for (p in 0 until 4) {
        val speed = 0.05f + p * 0.015f
        val phase = p * 1.7f
        val px = size.width * (0.24f + 0.26f * sin(bgTime * speed + phase)) + size.width * 0.06f
        val py = size.height * (0.20f + 0.14f * cos(bgTime * speed * 0.8f + phase * 1.3f)) + size.height * 0.05f
        val r = size.width * (0.05f + 0.02f * p)
        val t = ((bgTime * 0.06f + phase) % 1f + 1f) % 1f
        val a = when (p % 3) {
            0 -> GitSCyan
            1 -> GitSViolet
            else -> GitSAmber
        }
        val b = when (p % 3) {
            0 -> GitSViolet
            1 -> GitSAmber
            else -> GitSCyan
        }
        val color = lerp(a, b, t)
        val alpha = (0.08f + 0.05f * (p % 3)) * dim
        drawHoloPlanet(px, py, r, color.copy(alpha = alpha), bgTime * 0.4f + phase)
    }
}

private fun DrawScope.drawHoloPlanet(cx: Float, cy: Float, r: Float, color: Color, rot: Float) {
    rotate(rot * 180f, pivot = Offset(cx, cy)) {
        drawCircle(color, radius = r, center = Offset(cx, cy), style = Stroke(1f))
        drawOval(color, topLeft = Offset(cx - r * 1.4f, cy - r * 0.5f), size = Size(r * 2.8f, r), style = Stroke(1f))
        drawOval(color, topLeft = Offset(cx - r * 0.5f, cy - r * 1.4f), size = Size(r, r * 2.8f), style = Stroke(1f))
        drawCircle(color, radius = r * 0.18f, center = Offset(cx, cy))
    }
}

/** Цифровой дождь: головы яркие (белая подкраска), хвосты — затухающий зелёный. */
private fun DrawScope.drawRain(atlas: GlyphAtlas, rain: MatrixRain) {
    val cellH = atlas.cellH.toFloat()
    val active = rain.activeColumns
    val fadeStep = 0.80f
    for (i in 0 until active) {
        val col = rain.columns[i]
        val x = (i + columnJitter(i)) / active * size.width
        val headY = col.y * size.height
        val headCell = floor(headY / cellH).toInt()
        val frac = headY - headCell * cellH
        drawGlyph(atlas, cellGlyph(col.seed, headCell, atlas.glyphCount), x, headY, 1f, whiteHead = true)
        var alpha = 0.72f
        for (k in 1 until col.tailLen) {
            val row = headCell - k
            alpha *= fadeStep
            if (alpha < 0.03f) break
            drawGlyph(atlas, cellGlyph(col.seed, row, atlas.glyphCount), x, row * cellH + frac, alpha, whiteHead = false)
        }
    }
}

private fun DrawScope.drawGlyph(
    atlas: GlyphAtlas,
    glyph: Int,
    x: Float,
    y: Float,
    alpha: Float,
    whiteHead: Boolean,
) {
    val col = glyph % atlas.cols
    val row = glyph / atlas.cols
    drawImage(
        image = atlas.bitmap,
        srcOffset = IntOffset(col * atlas.cellW, row * atlas.cellH),
        srcSize = IntSize(atlas.cellW, atlas.cellH),
        dstOffset = IntOffset(x.toInt(), y.toInt()),
        dstSize = IntSize(atlas.cellW, atlas.cellH),
        alpha = alpha,
        colorFilter = if (whiteHead) ColorFilter.tint(Color.White) else null,
    )
}

/** Вертикальные глитчи: RGB-сплит полосы + сдвинутая колонка, пакетами раз в ~3–8 с. */
private fun DrawScope.drawGlitches(bgTime: Float) {
    val period = 5.5f
    val idx = floor(bgTime / period).toInt()
    val r = Random(idx * 31 + 0x7F4A7C15)
    val offset = r.nextFloat() * (period - 0.4f)
    val start = idx * period + offset
    val dur = 0.18f + r.nextFloat() * 0.15f
    val local = bgTime - start
    if (local < 0f || local > dur) return
    val t = local / dur
    val fade = 1f - t

    val bands = 2 + r.nextInt(3)
    for (b in 0 until bands) {
        val y = size.height * (0.1f + 0.15f * b + 0.3f * t)
        val h = size.height * (0.008f + 0.02f * r.nextFloat())
        drawRect(GitSRed.copy(alpha = 0.20f * fade), topLeft = Offset(-3f, y), size = Size(size.width, h))
        drawRect(GitSCyan.copy(alpha = 0.20f * fade), topLeft = Offset(3f, y), size = Size(size.width, h))
        drawRect(GitSGreen.copy(alpha = 0.10f * fade), topLeft = Offset(0f, y), size = Size(size.width, h))
    }

    val sx = size.width * (0.2f + 0.6f * r.nextFloat())
    val sw = size.width * (0.05f + 0.10f * t)
    val shift = (r.nextFloat() - 0.5f) * 24f * t
    drawRect(GitSCyan.copy(alpha = 0.08f * fade), topLeft = Offset(sx + shift, 0f), size = Size(sw, size.height))
}
