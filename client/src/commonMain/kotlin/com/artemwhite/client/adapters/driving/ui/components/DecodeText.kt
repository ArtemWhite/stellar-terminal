package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.delay

/**
 * Эффект «расшифровки» текста, как при подборе пароля. Не меняет данные — только
 * способ визуального появления строки. Символы «встают на место» слева направо
 * волной, у каждого свой случайный (детерминированный по индексу) момент фиксации,
 * поэтому волна живая. Буквы скремблируются каной/hex/символами/блоками, цифры
 * крутятся «барабаном» 0–9, пробелы и знаки препинания фиксируются сразу.
 *
 * Один [withFrameNanos]-цикл на элемент (без таймеров на символ): промежуточный
 * символ детерминированно выводится из (индекс, тик), тик = elapsed / tickMs.
 */

// Палитра эффекта (CSS-переменные из промта, переведённые в Compose-константы).
internal val DecodeIdle = Color(0xFF2A8F9C) // --decode-idle
internal val DecodeFlash = Color(0xFFEAFFF4) // --decode-flash

private const val KATAKANA = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ"
private const val HEX = "0123456789ABCDEF"
private const val SYMBOLS = "#%&@\$?/\\<>=+*"
private const val BLOCKS = "█▓▒░"
private const val DIGITS = "0123456789"
private val POOL = (KATAKANA + HEX + SYMBOLS + BLOCKS).toList()

/** Фаза одного символа в текущий момент декодирования. */
internal enum class DecodePhase { SCRAMBLE, FLASH, SETTLED }

/** Один символ строки в момент [elapsedMs]. */
internal data class DecodedChar(val ch: Char, val phase: DecodePhase)

/** Хеш для детерминированного «случайного» выбора символа/джиттера. */
private fun hash(seed: Int, i: Int, salt: Long): Int {
    var h = seed xor (i * 0x9E3779B9.toInt()) xor (salt.toInt() * 0x85EBCA6B.toInt())
    h = h xor (h ushr 16)
    h *= 0x7FEB352D.toInt()
    h = h xor (h ushr 15)
    h *= 0x846CA68B.toInt()
    h = h xor (h ushr 16)
    return h
}

/** Детерминированный разброс момента фиксации символа, ±150 мс. */
private fun jitterMs(seed: Int, i: Int): Int = (hash(seed, i, 0L) % 301) - 150

/** Промежуточный символ для ещё не зафиксированной позиции. */
private fun scrambleFor(seed: Int, i: Int, tick: Long, final: Char): Char {
    val h = hash(seed, i, tick)
    return if (final.isDigit()) DIGITS[((h % DIGITS.length) + DIGITS.length) % DIGITS.length]
    else POOL[((h % POOL.size) + POOL.size) % POOL.size]
}

/** Фиксируется ли символ сразу (пробел/пунктуация — читается «форма» слова). */
private fun Char.fixesImmediately(): Boolean = !isLetterOrDigit()

/** Момент (мс), после которого строка [target] полностью расшифрована. */
internal fun decodeDoneAtMs(target: String, staggerMs: Int, flashMs: Int, seed: Int): Long {
    var maxMs = 0L
    for (i in target.indices) {
        val c = target[i]
        if (c.fixesImmediately()) continue
        val fixMs = i.toLong() * staggerMs + jitterMs(seed, i)
        maxMs = maxOf(maxMs, fixMs + flashMs)
    }
    return maxMs
}

/** Чистая функция кадра декодирования (тестируется без Compose-окружения). */
internal fun decodeFrame(
    target: String,
    elapsedMs: Long,
    staggerMs: Int = 40,
    flashMs: Int = 120,
    tickMs: Int = 50,
    seed: Int = 0,
): List<DecodedChar> {
    val tick = elapsedMs / tickMs
    return target.mapIndexed { i, final ->
        if (final.fixesImmediately()) {
            DecodedChar(final, DecodePhase.SETTLED)
        } else {
            val fixMs = i.toLong() * staggerMs + jitterMs(seed, i)
            when {
                elapsedMs < fixMs -> DecodedChar(scrambleFor(seed, i, tick, final), DecodePhase.SCRAMBLE)
                elapsedMs < fixMs + flashMs -> DecodedChar(final, DecodePhase.FLASH)
                else -> DecodedChar(final, DecodePhase.SETTLED)
            }
        }
    }
}

/**
 * Текст с эффектом расшифровки.
 *
 * @param text финальный текст (данные не меняются).
 * @param color финальный цвет раскрытого текста.
 * @param style финальный стиль (шрифт/размер).
 * @param key ключ перезапуска анимации (по умолчанию — сам текст).
 * @param startDelayMs каскадная задержка строки в группе (80–120 мс между полями).
 * @param staggerMs шаг волны слева-направо между символами.
 * @param flashMs длительность яркой вспышки в момент фиксации символа.
 * @param flashColor цвет вспышки в момент фиксации (по умолчанию бело-зелёный;
 *   для статусов — красный).
 * @param tickMs частота смены скрембл-символа.
 * @param speedFactor множитель времени (2.0 — вдвое быстрее; для повторного открытия).
 * @param skip мгновенно показать финальный текст без анимации (тап/редюс-моушн).
 * @param onProgress 0..1 — прогресс расшифровки (для полосы DECRYPTING/ACCESS GRANTED).
 */
@Composable
fun DecodeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color,
    style: TextStyle,
    key: Any? = null,
    startDelayMs: Int = 0,
    staggerMs: Int = 40,
    flashMs: Int = 120,
    flashColor: Color = DecodeFlash,
    tickMs: Int = 50,
    speedFactor: Float = 1f,
    skip: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    onProgress: ((Float) -> Unit)? = null,
) {
    val seed = (key ?: text).hashCode()
    var elapsed by remember(key) { mutableStateOf(0L) }

    LaunchedEffect(key, skip) {
        if (skip) {
            elapsed = Long.MAX_VALUE / 4
            onProgress?.invoke(1f)
            return@LaunchedEffect
        }
        elapsed = 0L
        onProgress?.invoke(0f)
        if (startDelayMs > 0) delay(startDelayMs.toLong())
        val doneAt = decodeDoneAtMs(text, staggerMs, flashMs, seed)
        val start = withFrameNanos { it }
        var done = false
        while (!done) {
            withFrameNanos { now ->
                val ms = ((now - start) / 1_000_000.0 * speedFactor).toLong()
                elapsed = ms
                onProgress?.invoke((ms.toFloat() / doneAt.coerceAtLeast(1L)).coerceIn(0f, 1f))
                if (ms >= doneAt) done = true
            }
        }
        onProgress?.invoke(1f)
    }

    val frame = decodeFrame(text, elapsed, staggerMs, flashMs, tickMs, seed)
    val allSettled = elapsed >= decodeDoneAtMs(text, staggerMs, flashMs, seed)

    val annotated = buildAnnotatedString {
        frame.forEach { dc ->
            val c = when (dc.phase) {
                DecodePhase.SCRAMBLE -> DecodeIdle
                DecodePhase.FLASH -> flashColor
                DecodePhase.SETTLED -> color
            }
            withStyle(SpanStyle(color = c)) { append(dc.ch) }
        }
    }

    Text(
        text = annotated,
        modifier = modifier,
        // На время анимации — строго моноширинный, чтобы строка не «прыгала».
        style = if (allSettled) style else style.copy(fontFamily = FontFamily.Monospace),
        maxLines = maxLines,
        overflow = overflow,
        softWrap = softWrap,
    )
}

/** Полоса «DECRYPTING… 63%» → зелёный штамп «ACCESS GRANTED» после завершения. */
@Composable
fun DecodeProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    granted: Boolean = false,
) {
    val pct = (progress * 100f).toInt().coerceIn(0, 100)
    val label = if (granted) "ACCESS GRANTED / ДОСТУП ОТКРЫТ" else "DECRYPTING… $pct%"
    val color = if (granted) DecodeFlash else DecodeIdle
    Text(
        text = label,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
