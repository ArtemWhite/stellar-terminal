package com.artemwhite.client.core.domain.catalog

import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.testutil.sampleSpaceObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Характеризационные тесты клиентской сортировки каталога: чистая функция
 * [sortObjects] не меняет фильтры/данные API, а только переупорядочивает список.
 */
class CatalogSortTest {

    // --- NAME ---

    @Test
    fun nameSortIsCaseInsensitiveAscending() {
        val a = sampleSpaceObject(id = "a", name = "alpha")
        val b = sampleSpaceObject(id = "b", name = "Beta")
        val c = sampleSpaceObject(id = "c", name = "gamma")
        assertEquals(
            listOf("alpha", "Beta", "gamma"),
            sortObjects(listOf(c, a, b), CatalogSortField.NAME, SortDirection.ASC).map { it.name },
        )
    }

    @Test
    fun nameSortDescending() {
        val a = sampleSpaceObject(id = "a", name = "alpha")
        val b = sampleSpaceObject(id = "b", name = "Beta")
        assertEquals(
            listOf("Beta", "alpha"),
            sortObjects(listOf(a, b), CatalogSortField.NAME, SortDirection.DESC).map { it.name },
        )
    }

    @Test
    fun equalNamesAreTieBrokenById() {
        val a = sampleSpaceObject(id = "b", name = "ALPHA")
        val b = sampleSpaceObject(id = "a", name = "alpha")
        assertEquals(
            listOf("a", "b"),
            sortObjects(listOf(a, b), CatalogSortField.NAME, SortDirection.ASC).map { it.id },
        )
    }

    // --- TYPE ---

    @Test
    fun typeSortsByCategoryOrdinalThenSubtypeThenName() {
        // Категория сортируется по порядку объявления enum: SATELLITE(0) < STAR(1) < PLANET(2).
        // Внутри SATELLITE первичен визуальный тип: STATION(0) < STARLINK(1).
        val station = sampleSpaceObject(id = "s1", name = "ISS", subcategory = SatelliteSubcategory.STATION)
        val starlink = sampleSpaceObject(id = "s2", name = "STARLINK-1", subcategory = SatelliteSubcategory.COMMUNICATION)
        val star = sampleSpaceObject(id = "p1", name = "Проксима", category = ObjectCategory.STAR)
        val planet = sampleSpaceObject(id = "p2", name = "Марс", category = ObjectCategory.PLANET)

        assertEquals(
            listOf("s1", "s2", "p1", "p2"),
            sortObjects(listOf(planet, starlink, star, station), CatalogSortField.TYPE, SortDirection.ASC).map { it.id },
        )
    }

    @Test
    fun typeSortOrdersSatelliteSubtypesBySpaceObjectTypeOrdinal() {
        // Внутри категории SATELLITE первичен визуальный тип (порядок SpaceObjectType):
        // STATION(0) < GNSS(3) < OTHER_SAT(6).
        val other = sampleSpaceObject(
            id = "o",
            name = "METEOR-M",
            subcategory = SatelliteSubcategory.SCIENTIFIC,
            orbitalElements = OrbitalElements(periodDays = 0.1),
        )
        val gnss = sampleSpaceObject(id = "g", name = "GPS-1", subcategory = SatelliteSubcategory.NAVIGATION)
        val station = sampleSpaceObject(id = "s", name = "ISS", subcategory = SatelliteSubcategory.STATION)
        assertEquals(
            listOf("s", "g", "o"),
            sortObjects(listOf(other, gnss, station), CatalogSortField.TYPE, SortDirection.ASC).map { it.id },
        )
    }

    // --- STATUS ---

    @Test
    fun statusSortsByOrdinalThenName() {
        // Порядок ObjectStatus: ACTIVE(0) < INACTIVE(1) < DECAYED(2) < STALE(3).
        val decayed = sampleSpaceObject(id = "d", name = "Zulu", status = ObjectStatus.DECAYED)
        val activeA = sampleSpaceObject(id = "a1", name = "Alpha", status = ObjectStatus.ACTIVE)
        val activeB = sampleSpaceObject(id = "a2", name = "Beta", status = ObjectStatus.ACTIVE)
        assertEquals(
            listOf("a1", "a2", "d"),
            sortObjects(listOf(decayed, activeB, activeA), CatalogSortField.STATUS, SortDirection.ASC).map { it.id },
        )
    }

    @Test
    fun statusSortDescending() {
        val active = sampleSpaceObject(id = "a", name = "Alpha", status = ObjectStatus.ACTIVE)
        val stale = sampleSpaceObject(id = "s", name = "Zulu", status = ObjectStatus.STALE)
        assertEquals(
            listOf("s", "a"),
            sortObjects(listOf(active, stale), CatalogSortField.STATUS, SortDirection.DESC).map { it.id },
        )
    }

    // --- UPDATED ---

    @Test
    fun updatedSortsChronologically() {
        val old = sampleSpaceObject(id = "old", name = "Old", updatedAt = "2023-01-01T00:00:00Z")
        val mid = sampleSpaceObject(id = "mid", name = "Mid", updatedAt = "2024-06-15T12:30:00Z")
        val recent = sampleSpaceObject(id = "recent", name = "Recent", updatedAt = "2024-06-15T12:30:01Z")
        assertEquals(
            listOf("old", "mid", "recent"),
            sortObjects(listOf(recent, old, mid), CatalogSortField.UPDATED, SortDirection.ASC).map { it.id },
        )
        assertEquals(
            listOf("recent", "mid", "old"),
            sortObjects(listOf(recent, old, mid), CatalogSortField.UPDATED, SortDirection.DESC).map { it.id },
        )
    }

    @Test
    fun updatedOrdersByTimezoneAdjustedInstant() {
        // 03:00+03:00 == 00:00Z (один и тот же момент), оба строго раньше 00:00:01Z.
        val earlier = sampleSpaceObject(id = "e", name = "E", updatedAt = "2024-01-01T00:00:00Z")
        val later = sampleSpaceObject(id = "l", name = "L", updatedAt = "2024-01-01T00:00:01Z")
        val offset = sampleSpaceObject(id = "o", name = "O", updatedAt = "2024-01-01T03:00:00+03:00")
        assertEquals(
            listOf("e", "o", "l"),
            sortObjects(listOf(later, offset, earlier), CatalogSortField.UPDATED, SortDirection.ASC).map { it.id },
        )
    }

    @Test
    fun updatedUnparseableFallsBackToLexicographicAndNeverThrows() {
        val unparseable = sampleSpaceObject(id = "u", name = "U", updatedAt = "not-a-date")
        val alsoUnparseable = sampleSpaceObject(id = "v", name = "V", updatedAt = "another")
        val parseable = sampleSpaceObject(id = "p", name = "P", updatedAt = "2024-01-01T00:00:00Z")
        // Распознаваемая строка идёт раньше нераспознаваемых; нераспознаваемые — лексикографически.
        assertEquals(
            listOf("p", "v", "u"),
            sortObjects(listOf(unparseable, parseable, alsoUnparseable), CatalogSortField.UPDATED, SortDirection.ASC).map { it.id },
        )
    }

    // --- стабильность / детерминизм ---

    @Test
    fun sortIsStableForEqualKeys() {
        // Одинаковые имя (без учёта регистра) и id => компаратор считает объекты равными,
        // поэтому стабильная сортировка сохраняет их исходный порядок.
        val a = sampleSpaceObject(id = "same", name = "ALPHA")
        val b = sampleSpaceObject(id = "same", name = "alpha")
        assertEquals(
            listOf(a, b),
            sortObjects(listOf(a, b), CatalogSortField.NAME, SortDirection.ASC),
        )
    }

    @Test
    fun sortIsDeterministic() {
        val objects = listOf(
            sampleSpaceObject(id = "1", name = "Beta", category = ObjectCategory.STAR),
            sampleSpaceObject(id = "2", name = "Alpha", category = ObjectCategory.PLANET),
            sampleSpaceObject(id = "3", name = "Beta", category = ObjectCategory.STAR),
        )
        val once = sortObjects(objects, CatalogSortField.TYPE, SortDirection.DESC)
        val twice = sortObjects(objects, CatalogSortField.TYPE, SortDirection.DESC)
        assertEquals(once, twice)
    }

    // --- parseIsoInstant ---

    @Test
    fun parseIsoInstantHandlesCommonFormats() {
        assertEquals(0L, parseIsoInstant("1970-01-01T00:00:00Z"))
        assertEquals(0L, parseIsoInstant("1970-01-01 00:00:00Z"))
        assertEquals(1704153600L, parseIsoInstant("2024-01-02T00:00:00Z"))
        assertEquals(0L, parseIsoInstant("1970-01-01T03:00:00+03:00"))
        assertEquals(parseIsoInstant("2024-01-01T00:00:00Z"), parseIsoInstant("2024-01-01T03:00:00+03:00"))
        assertEquals(parseIsoInstant("2024-01-01T00:00:00.000Z"), parseIsoInstant("2024-01-01T00:00:00Z"))
    }

    @Test
    fun parseIsoInstantReturnsNullForGarbage() {
        assertNull(parseIsoInstant(""))
        assertNull(parseIsoInstant("not a date"))
        assertNull(parseIsoInstant("2024-13-40T00:00:00Z"))
        assertNull(parseIsoInstant("2024-01-02T25:00:00Z"))
    }
}
