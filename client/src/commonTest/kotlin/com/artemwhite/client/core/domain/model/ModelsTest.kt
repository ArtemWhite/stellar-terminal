package com.artemwhite.client.core.domain.model

import com.artemwhite.client.adapters.driven.catalog.CatalogObjectDto
import com.artemwhite.client.adapters.driven.catalog.CatalogPageDto
import com.artemwhite.client.adapters.driven.catalog.toDomain
import com.artemwhite.client.adapters.driven.catalog.toDto
import com.artemwhite.client.adapters.driven.satellite.PositionDto
import com.artemwhite.client.adapters.driven.satellite.toDomain
import com.artemwhite.client.adapters.driven.satellite.toDto
import com.artemwhite.client.adapters.driven.user.AuthResponseDto
import com.artemwhite.client.adapters.driven.user.toDomain
import com.artemwhite.client.adapters.driven.user.toDto
import com.artemwhite.client.testutil.sampleAuthResponse
import com.artemwhite.client.testutil.samplePosition
import com.artemwhite.client.testutil.sampleSpaceObject
import com.artemwhite.client.testutil.sampleUser
import com.artemwhite.client.testutil.testJson
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Характеризационные тесты проводного формата. Домен больше не @Serializable:
 * JSON-граница — в adapters/driven (DTO + мапперы). Поэтому «round-trip» теперь
 * проверяет цепочку домен → DTO → JSON → DTO → домен и неизменность enum-имён.
 */
class ModelsTest {

    @Test
    fun spaceObjectRoundTrips() {
        val obj = sampleSpaceObject()
        val json = testJson.encodeToString(obj.toDto())
        assertEquals(obj, testJson.decodeFromString<CatalogObjectDto>(json).toDomain())
    }

    @Test
    fun spaceObjectWithoutSubcategoryDecodesWithNull() {
        val json = """{"id":"1","name":"X","category":"STAR","description":"d","sourceId":"s","sourceType":"SIMBAD","status":"ACTIVE","createdAt":"c","updatedAt":"u"}"""
        assertNull(testJson.decodeFromString<CatalogObjectDto>(json).toDomain().subcategory)
    }

    @Test
    fun spaceObjectWithOrbitalElementsAndParentRoundTrips() {
        val obj =
            sampleSpaceObject(
                category = ObjectCategory.PLANET,
                orbitalElements =
                    OrbitalElements(
                        semiMajorAxisAu = 5.2,
                        eccentricity = 0.048,
                        inclinationDeg = 1.3,
                        nodeDeg = 100.5,
                        argumentOfPeriapsisDeg = 273.5,
                        meanAnomalyDeg = 20.0,
                        periodDays = 4332.6,
                    ),
                parentObjectId = "planet-123",
            )
        assertEquals(obj, testJson.decodeFromString<CatalogObjectDto>(testJson.encodeToString(obj.toDto())).toDomain())
    }

    @Test
    fun spaceObjectWithoutOrbitalElementsDecodesWithNull() {
        val json = """{"id":"1","name":"X","category":"STAR","description":"d","sourceId":"s","sourceType":"SIMBAD","status":"ACTIVE","createdAt":"c","updatedAt":"u"}"""
        val obj = testJson.decodeFromString<CatalogObjectDto>(json).toDomain()
        assertNull(obj.orbitalElements)
        assertNull(obj.parentObjectId)
    }

    @Test
    fun nasaSbdbEnumSerializesByName() {
        assertEquals("\"NASA_SBDB\"", testJson.encodeToString(SourceType.NASA_SBDB))
    }

    @Test
    fun pageRoundTrips() {
        val page = Page(items = listOf(sampleSpaceObject()), page = 0, size = 200, total = 1)
        val dto = CatalogPageDto(items = page.items.map { it.toDto() }, page = page.page, size = page.size, total = page.total)
        assertEquals(page, testJson.decodeFromString<CatalogPageDto>(testJson.encodeToString(dto)).toDomain())
    }

    @Test
    fun unknownFieldsAreTolerated() {
        val json = """{"id":"1","name":"X","category":"STAR","description":"d","sourceId":"s","sourceType":"SIMBAD","status":"ACTIVE","createdAt":"c","updatedAt":"u","extraField":123,"nested":{"a":1}}"""
        assertEquals("X", testJson.decodeFromString<CatalogObjectDto>(json).toDomain().name)
    }

    @Test
    fun enumsSerializeByName() {
        assertEquals("\"SATELLITE\"", testJson.encodeToString(ObjectCategory.SATELLITE))
        assertEquals("\"ACTIVE\"", testJson.encodeToString(ObjectStatus.ACTIVE))
        assertEquals("\"NAVIGATION\"", testJson.encodeToString(SatelliteSubcategory.NAVIGATION))
        assertEquals("\"CELESTRAK\"", testJson.encodeToString(SourceType.CELESTRAK))
        assertEquals("\"ADMIN\"", testJson.encodeToString(Role.ADMIN))
    }

    @Test
    fun enumsRoundTripByName() {
        for (category in ObjectCategory.entries) {
            assertEquals(category, testJson.decodeFromString<ObjectCategory>(testJson.encodeToString(category)))
        }
    }

    @Test
    fun positionRoundTrips() {
        val position = samplePosition()
        val json = testJson.encodeToString(position.toDto())
        assertEquals(position, testJson.decodeFromString<PositionDto>(json).toDomain())
    }

    @Test
    fun authResponseRoundTrips() {
        val auth = sampleAuthResponse(user = sampleUser(), token = "tok-1")
        assertEquals(auth, testJson.decodeFromString<AuthResponseDto>(testJson.encodeToString(auth.toDto())).toDomain())
    }
}
