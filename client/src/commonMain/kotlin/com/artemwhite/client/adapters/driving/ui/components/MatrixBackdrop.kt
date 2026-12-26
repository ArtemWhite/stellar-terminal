package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.Canvas as MatrixCanvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.GitSGreen
import com.artemwhite.client.adapters.driving.ui.theme.GitSRed
import com.artemwhite.client.adapters.driving.ui.theme.MapBackground
import com.artemwhite.client.core.domain.settings.BackgroundEffects
import kotlin.math.floor
import kotlin.random.Random

/**
 * Фон «Матрица» для экранов со списками объектов (каталог, избранное, поиск).
 * Только вертикальные колонки глифов (катакана/цифры/hex) и редкие вертикальные
 * глитчи — без планет, колец, градиентных шаров и виньеток. Яркость низкая (6–12%),
 * чтобы текст карточек оставался читаемым. Пауза, когда окно не в фокусе.
 *
 * Глифы рисуются не посимвольно: один раз строится [GlyphAtlas] (сетка в [ImageBitmap]),
 * затем каждый столбец рисуется вызовом drawImage(src = ячейка атласа). Замер времени
 * кадра и автоснижение числа столбцов при просадке ниже ~30 fps.
 */

/** Размер пула столбцов дождя (максимум для плотного растра на широком экране). */
internal const val MATRIX_COLUMNS_MAX = 160

/** Минимальное число столбцов дождя, до которого режем кадр при перегрузке. */
internal const val MATRIX_COLUMNS_MIN = 24

/** Порог скользящего среднего кадра (с), выше которого (ниже ~30 fps) дождь урезается. */
internal const val MATRIX_FRAME_BUDGET_OVER = 0.033f

/** Порог (с), ниже которого дождь наращивается до цели. */
internal const val MATRIX_FRAME_BUDGET_UNDER = 0.028f

/** Целевое расстояние между колонками (px) при FULL. */
private const val GLYPH_COLUMN_SPACING = 16f

/** Ширина/высота ячейки глифа в атласе (px). */
private const val GLYPH_CELL_W = 16
private const val GLYPH_CELL_H = 20

/** Яркость головы/хвоста колонки (низкая, чтобы не забивать текст карточек). */
private const val RAIN_HEAD_ALPHA = 0.20f
private const val RAIN_TAIL_START = 0.12f
private const val RAIN_FADE_STEP = 0.80f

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
 * Фон «Матрица» как Composable: владеет состоянием дождя, атласом глифов и циклом кадра,
 * ведёт скользящее среднее кадра для автоснижения столбцов и ставит паузу без фокуса окна.
 */
@Composable
fun MatrixBackdrop(effects: BackgroundEffects, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall
    val rain = remember { MatrixRain(MATRIX_COLUMNS_MAX) }
    val atlas = remember { buildGlyphAtlas(textMeasurer, labelStyle) }
    val focused = LocalWindowInfo.current.isWindowFocused
    val focusedState = rememberUpdatedState(focused)
    val effectsState = rememberUpdatedState(effects)
    var bgTime by remember { mutableFloatStateOf(0f) }
    var emaDt by remember { mutableFloatStateOf(0.033f) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = (now - last) / 1_000_000_000.0
                    emaDt = emaDt * 0.9f + dt.toFloat() * 0.1f
                    if (focusedState.value) {
                        bgTime += dt.toFloat()
                        if (effectsState.value != BackgroundEffects.OFF) {
                            rain.advance(dt.toFloat(), 1f)
                        }
                    }
                }
                last = now
            }
        }
    }

    MatrixCanvas(modifier) {
        val full = (size.width / GLYPH_COLUMN_SPACING).toInt().coerceIn(MATRIX_COLUMNS_MIN, MATRIX_COLUMNS_MAX)
        val desired = if (effects == BackgroundEffects.LOW) (full / 2).coerceAtLeast(MATRIX_COLUMNS_MIN) else full
        rain.setActiveColumns(
            when {
                effects == BackgroundEffects.OFF -> rain.activeColumns
                emaDt > MATRIX_FRAME_BUDGET_OVER -> (desired / 3).coerceAtLeast(MATRIX_COLUMNS_MIN)
                emaDt < MATRIX_FRAME_BUDGET_UNDER -> desired
                else -> rain.activeColumns
            },
        )
        drawMatrixBackdrop(bgTime, effects, atlas, rain)
    }
}

/**
 * Рисует фон-Матрицу: плоский тёмный фон + (при LOW/FULL) цифровой дождь + редкие глитчи.
 * Никаких планет, колец, градиентных шаров и виньеток.
 */
internal fun DrawScope.drawMatrixBackdrop(
    bgTime: Float,
    effects: BackgroundEffects,
    atlas: GlyphAtlas,
    rain: MatrixRain,
) {
    drawRect(MapBackground)
    if (effects != BackgroundEffects.OFF) {
        drawRain(atlas, rain)
        drawGlitches(bgTime)
    }
}

/** Цифровой дождь: яркая голова и затухающий хвост, низкая общая яркость. */
private fun DrawScope.drawRain(atlas: GlyphAtlas, rain: MatrixRain) {
    val cellH = atlas.cellH.toFloat()
    val active = rain.activeColumns
    for (i in 0 until active) {
        val col = rain.columns[i]
        val x = (i + columnJitter(i)) / active * size.width
        val headY = col.y * size.height
        val headCell = floor(headY / cellH).toInt()
        val frac = headY - headCell * cellH
        drawGlyph(atlas, cellGlyph(col.seed, headCell, atlas.glyphCount), x, headY, RAIN_HEAD_ALPHA, whiteHead = true)
        var alpha = RAIN_TAIL_START
        for (k in 1 until col.tailLen) {
            val row = headCell - k
            alpha *= RAIN_FADE_STEP
            if (alpha < 0.02f) break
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

/** Редкие вертикальные глитчи: RGB-сплит полосы + сдвинутая колонка, пакетами раз в ~5.5 с. */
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
