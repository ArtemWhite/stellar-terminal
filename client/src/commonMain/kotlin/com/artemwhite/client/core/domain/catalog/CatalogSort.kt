package com.artemwhite.client.core.domain.catalog

import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.satellite.spaceObjectType

/**
 * Клиентская сортировка каталога (чистый домен, без Compose/UI). Фильтры и данные API
 * не меняются — переупорядочивается только уже загруженный список.
 *
 * Порядок ключей:
 *  - [NAME] — имя без учёта регистра;
 *  - [TYPE] — порядковый номер категории (порядок объявления `ObjectCategory`), затем
 *    визуальный тип спутника (`SpaceObjectType`, у не-спутников — OTHER_SAT), затем имя;
 *  - [STATUS] — порядковый номер статуса (`ObjectStatus`: ACTIVE < INACTIVE < DECAYED <
 *    STALE), затем имя;
 *  - [UPDATED] — дата обновления (ISO-8601) хронологически; нераспознаваемые строки —
 *    лексикографически, после распознаваемых.
 */
enum class CatalogSortField { NAME, TYPE, STATUS, UPDATED }

/** Направление сортировки. */
enum class SortDirection { ASC, DESC }

/**
 * Стабильная сортировка объектов каталога. Компаратор всегда заканчивается тай-брейком
 * по [SpaceObject.id], поэтому результат детерминирован, а равные ключи сохраняют
 * исходный порядок (гарантия стабильности `sortedWith`).
 */
fun sortObjects(
    objects: List<SpaceObject>,
    field: CatalogSortField,
    direction: SortDirection,
): List<SpaceObject> {
    val comparator: Comparator<SpaceObject> = when (field) {
        CatalogSortField.NAME -> compareBy(
            { it.name.lowercase() },
            { it.id },
        )
        CatalogSortField.TYPE -> compareBy(
            { it.category.ordinal },
            { it.spaceObjectType().ordinal },
            { it.name.lowercase() },
            { it.id },
        )
        CatalogSortField.STATUS -> compareBy(
            { it.status.ordinal },
            { it.name.lowercase() },
            { it.id },
        )
        CatalogSortField.UPDATED -> Comparator<SpaceObject> { a, b ->
            updatedAtComparator.compare(a.updatedAt, b.updatedAt)
        }.thenBy { it.id }
    }
    val directed = if (direction == SortDirection.ASC) comparator else comparator.reversed()
    return objects.sortedWith(directed)
}

/** Число секунд в сутках (для перевода дней эпохи в секунды). */
private const val SECONDS_PER_DAY = 86_400L

/**
 * Сравнивает две ISO-8601 строки даты-времени: обе распознаваемые — хронологически,
 * обе нераспознаваемые — лексикографически; распознаваемая идёт раньше нераспознаваемой.
 */
private val updatedAtComparator: Comparator<String> = Comparator { a, b ->
    val ta = parseIsoInstant(a)
    val tb = parseIsoInstant(b)
    when {
        ta != null && tb != null -> ta.compareTo(tb)
        ta == null && tb == null -> a.compareTo(b)
        ta != null -> -1
        else -> 1
    }
}

/**
 * Разбирает ISO-8601 дату-время (`2024-01-02T00:00:00Z`; допускаются пробел-разделитель,
 * дробные секунды и часовой пояс `±HH[:MM]`) в целые секунды эпохи UTC.
 * Возвращает `null`, если строка не распознаётся, — никогда не бросает исключений.
 */
internal fun parseIsoInstant(s: String): Long? {
    val sep = s.indexOf('T').let { if (it >= 0) it else s.indexOf(' ') }
    if (sep <= 0) return null

    val dateFields = s.substring(0, sep).split('-')
    if (dateFields.size != 3) return null
    val year = dateFields[0].toIntOrNull() ?: return null
    val month = dateFields[1].toIntOrNull() ?: return null
    val day = dateFields[2].toIntOrNull() ?: return null
    if (month !in 1..12 || day !in 1..31) return null

    var timeBody = s.substring(sep + 1)
    var offsetSeconds = 0L
    if (timeBody.endsWith("Z", ignoreCase = true)) {
        timeBody = timeBody.dropLast(1)
    } else {
        // Часовой пояс `±HH[:MM]` — единственное место, где в части времени может
        // встретиться '+'/'-', поэтому ищем последнее вхождение.
        val tzSign = maxOf(timeBody.lastIndexOf('+'), timeBody.lastIndexOf('-'))
        if (tzSign > 0) {
            val tz = timeBody.substring(tzSign)
            val sign = if (tz.startsWith('-')) -1L else 1L
            val digits = tz.drop(1)
            val offset = when {
                digits.length == 5 && digits[2] == ':' -> {
                    val hh = digits.substring(0, 2).toIntOrNull() ?: return null
                    val mm = digits.substring(3, 5).toIntOrNull() ?: return null
                    hh * 3600 + mm * 60
                }
                digits.length == 4 -> {
                    val hh = digits.substring(0, 2).toIntOrNull() ?: return null
                    val mm = digits.substring(2, 4).toIntOrNull() ?: return null
                    hh * 3600 + mm * 60
                }
                digits.length == 2 -> (digits.toIntOrNull() ?: return null) * 3600
                else -> return null
            }
            offsetSeconds = sign * offset
            timeBody = timeBody.substring(0, tzSign)
        }
    }

    val timeFields = timeBody.split(':')
    if (timeFields.size != 3) return null
    val hour = timeFields[0].toIntOrNull() ?: return null
    val minute = timeFields[1].toIntOrNull() ?: return null
    val second = timeFields[2].substringBefore('.').toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59 || second !in 0..60) return null

    val days = daysFromCivil(year, month, day)
    return days * SECONDS_PER_DAY + hour * 3600 + minute * 60 + second - offsetSeconds
}

/**
 * Число дней от 1970-01-01 до даты `(year, month, day)` — классический алгоритм
 * «days from civil» (Говард Хиннант) без сторонних библиотек.
 */
private fun daysFromCivil(y: Int, m: Int, d: Int): Long {
    val yy = if (m <= 2) y - 1 else y
    val era = (if (yy >= 0) yy else yy - 399) / 400
    val yoe = yy - era * 400 // [0, 399]
    val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097L + doe - 719_468L
}
