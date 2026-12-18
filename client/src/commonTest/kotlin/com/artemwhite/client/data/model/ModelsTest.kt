package com.artemwhite.client.data.model

import com.artemwhite.client.testutil.sampleAuthResponse
import com.artemwhite.client.testutil.sampleSpaceObject
import com.artemwhite.client.testutil.sampleUser
import com.artemwhite.client.testutil.testJson
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ModelsTest {

    @Test
    fun spaceObjectRoundTrips() {
        val obj = sampleSpaceObject()
        assertEquals(obj, testJson.decodeFromString<SpaceObject>(testJson.encodeToString(obj)))
    }

    @Test
    fun spaceObjectWithoutSubcategoryDecodesWithNull() {
        val json = """{"id":"1","name":"X","category":"STAR","description":"d","sourceId":"s","sourceType":"SIMBAD","status":"ACTIVE","createdAt":"c","updatedAt":"u"}"""
        assertNull(testJson.decodeFromString<SpaceObject>(json).subcategory)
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
        assertEquals(obj, testJson.decodeFromString<SpaceObject>(testJson.encodeToString(obj)))
    }

    @Test
    fun spaceObjectWithoutOrbitalElementsDecodesWithNull() {
        val json = """{"id":"1","name":"X","category":"STAR","description":"d","sourceId":"s","sourceType":"SIMBAD","status":"ACTIVE","createdAt":"c","updatedAt":"u"}"""
        val obj = testJson.decodeFromString<SpaceObject>(json)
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
        assertEquals(page, testJson.decodeFromString<Page<SpaceObject>>(testJson.encodeToString(page)))
    }

    @Test
    fun unknownFieldsAreTolerated() {
        val json = """{"id":"1","name":"X","category":"STAR","description":"d","sourceId":"s","sourceType":"SIMBAD","status":"ACTIVE","createdAt":"c","updatedAt":"u","extraField":123,"nested":{"a":1}}"""
        assertEquals("X", testJson.decodeFromString<SpaceObject>(json).name)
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
        val position = Position(x = 1.0, y = -2.5, z = 3.0, vx = 0.1, vy = 0.2, vz = -0.3)
        assertEquals(position, testJson.decodeFromString<Position>(testJson.encodeToString(position)))
    }

    @Test
    fun authResponseRoundTrips() {
        val auth = sampleAuthResponse(user = sampleUser(), token = "tok-1")
        assertEquals(auth, testJson.decodeFromString<AuthResponse>(testJson.encodeToString(auth)))
    }
}
