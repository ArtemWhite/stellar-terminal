package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import com.artemwhite.client.adapters.driving.ui.theme.OrbitWatchTheme
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements
import com.artemwhite.client.core.domain.model.SatelliteSubcategory
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.satellite.DEFAULT_SATELLITE_TYPE_SETTINGS
import com.artemwhite.client.core.domain.satellite.SatelliteTypeSettings
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite.TrajectoryMode
import com.artemwhite.client.core.domain.spacemap.Camera
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE
import com.artemwhite.client.core.domain.spacemap.Vec3
import com.artemwhite.client.core.domain.spacemap.earthWorld
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Генератор скриншотов карты без окна (offscreen `renderComposeScene`): рендерит реальный
 * [drawSpaceMap] с синтетическим каталогом и пишет PNG в `build/screenshots/`.
 *  - `map_global_zoom1.png` / `map_global_zoom035.png` — обзор системы на двух уровнях зума:
 *    Солнце и планеты остаются видимыми (минимальная альфа не ниже 0.6);
 *  - `map_local_earth.png` — локальная карта Земли: непрозрачный диск с обрезанными по лимбу
 *    орбитами и без экваториального «бублика» (GEO-плоскости разнесены);
 *  - `map_swarm_10k.png` — рой из 10 000 спутников Starlink без спутывания.
 */
class SpaceMapScreenshotTest {

    @Test
    fun generateMapScreenshots() {
        val outDir = File("build/screenshots")
        val catalog = buildCatalog()
        val swarm = buildSwarm(10_000)

        // (a) Обзор системы: зум 1.0 и глубокое отдаление 0.35 — Солнце не гаснет.
        renderMap(
            objects = catalog,
            camera = Camera(yaw = 0.0, pitch = 0.5, zoom = 1.0, center = Vec3(0.0, 0.0, 0.0)),
            showAllSatellites = false,
        ).writePng(File(outDir, "map_global_zoom1.png"))

        renderMap(
            objects = catalog,
            camera = Camera(yaw = 0.0, pitch = 0.5, zoom = 0.35, center = Vec3(0.0, 0.0, 0.0)),
            showAllSatellites = false,
        ).writePng(File(outDir, "map_global_zoom035.png"))

        // (b) Локальная карта Земли: непрозрачный диск, обрезанные орбиты, без бублика.
        val earth = earthWorld(catalog, 0.0)
        renderMap(
            objects = catalog,
            camera = Camera(yaw = 0.0, pitch = 0.5, zoom = 7.0, center = earth),
            showAllSatellites = true,
            satelliteTypes = orbitTypes,
        ).writePng(File(outDir, "map_local_earth.png"))

        // (c) Рой 10 000 спутников (без орбитных линий — только батч-точки).
        val swarmEarth = earthWorld(swarm, 0.0)
        renderMap(
            objects = swarm,
            camera = Camera(yaw = 0.0, pitch = 0.5, zoom = 7.0, center = swarmEarth),
            showAllSatellites = true,
            satelliteTypes = DEFAULT_SATELLITE_TYPE_SETTINGS,
        ).writePng(File(outDir, "map_swarm_10k.png"))

        assertTrue(File(outDir, "map_global_zoom1.png").length() > 0, "no zoom1 screenshot")
        assertTrue(File(outDir, "map_global_zoom035.png").length() > 0, "no zoom0.35 screenshot")
        assertTrue(File(outDir, "map_local_earth.png").length() > 0, "no local-earth screenshot")
        assertTrue(File(outDir, "map_swarm_10k.png").length() > 0, "no swarm screenshot")
    }

    /** Рендерит [drawSpaceMap] в offscreen-сцену и возвращает PNG-изображение. */
    private fun renderMap(
        objects: List<SpaceObject>,
        camera: Camera,
        showAllSatellites: Boolean,
        satelliteTypes: Map<SpaceObjectType, SatelliteTypeSettings> = DEFAULT_SATELLITE_TYPE_SETTINGS,
    ): Image = renderComposeScene(width = 1040, height = 1040, density = Density(1f)) {
        OrbitWatchTheme {
            val textMeasurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.typography.labelSmall
            Canvas(Modifier.fillMaxSize()) {
                drawSpaceMap(
                    objects = objects,
                    days = 0.0,
                    camera = camera,
                    focusObjectId = null,
                    selectedId = null,
                    pulse = 0f,
                    trajectoryTypes = emptySet(),
                    trajectoryCount = 0,
                    filterCategories = emptySet(),
                    filterStatus = null,
                    objectFractions = emptyMap(),
                    showAllSatellites = showAllSatellites,
                    satelliteTypes = satelliteTypes,
                    visibleSatelliteIds = null,
                    stationReveal = 1.0,
                    satelliteRevealT = 1.0,
                    orbitShellBase = ORBIT_SHELL_BASE,
                    reveal = 1f,
                    earthHover = false,
                    hoveredSatId = null,
                    labelFade = emptyMap(),
                    labelTargetsOut = null,
                    textMeasurer = textMeasurer,
                    labelStyle = labelStyle,
                )
            }
        }
    }

    private fun Image.writePng(file: File) {
        val data = encodeToData(EncodedImageFormat.PNG) ?: error("PNG encode failed for $file")
        file.parentFile.mkdirs()
        file.writeBytes(data.bytes)
    }

    /** Небольшой смешанный каталог спутников: GEO-пояс, Starlink, OneWeb, GNSS, WEATHER, станция. */
    private fun buildCatalog(): List<SpaceObject> {
        val out = ArrayList<SpaceObject>()
        for (i in 1..6) out += sat("geo-$i", "GEO-$i", periodDays = 1.0)
        for (i in 1..20) out += sat("starlink-$i", "STARLINK-$i", periodDays = 0.065)
        for (i in 1..10) out += sat("oneweb-$i", "ONEWEB-$i", periodDays = 0.05)
        for (i in 1..5) out += sat("gnss-$i", "GNSS-$i", periodDays = 0.5, subcategory = SatelliteSubcategory.NAVIGATION)
        for (i in 1..4) out += sat("weather-$i", "WEATHER-$i", periodDays = 0.07, subcategory = SatelliteSubcategory.WEATHER)
        out += sat("iss", "ISS (ЗАРЯ)", periodDays = 0.064, subcategory = SatelliteSubcategory.STATION)
        return out
    }

    /** Рой из [n] спутников Starlink: детерминированный разброс по id (наклон/узел/фаза). */
    private fun buildSwarm(n: Int): List<SpaceObject> =
        (0 until n).map { i -> sat("starlink-$i", "STARLINK-$i", periodDays = 0.065) }

    private fun sat(
        id: String,
        name: String,
        periodDays: Double,
        subcategory: SatelliteSubcategory = SatelliteSubcategory.SCIENTIFIC,
    ): SpaceObject = SpaceObject(
        id = id,
        name = name,
        category = ObjectCategory.SATELLITE,
        subcategory = subcategory,
        description = name,
        sourceId = "celestrak-$id",
        sourceType = SourceType.CELESTRAK,
        status = ObjectStatus.ACTIVE,
        createdAt = "2024-01-01T00:00:00Z",
        updatedAt = "2024-01-02T00:00:00Z",
        orbitalElements = OrbitalElements(
            periodDays = periodDays,
            inclinationDeg = null,
            nodeDeg = null,
            meanAnomalyDeg = null,
        ),
    )

    private companion object {
        /** Орбиты для локальной карты: GEO-плоскости разнесены (без бублика), Starlink — хвостом. */
        val orbitTypes: Map<SpaceObjectType, SatelliteTypeSettings> =
            DEFAULT_SATELLITE_TYPE_SETTINGS + mapOf(
                SpaceObjectType.GEO to SatelliteTypeSettings(
                    visible = true,
                    trajectoryMode = TrajectoryMode.FULL_ORBIT,
                    lineOpacity = 0.8f,
                ),
                SpaceObjectType.STARLINK to SatelliteTypeSettings(
                    visible = true,
                    trajectoryMode = TrajectoryMode.TAIL,
                    lineOpacity = 0.5f,
                ),
                SpaceObjectType.GNSS to SatelliteTypeSettings(
                    visible = true,
                    trajectoryMode = TrajectoryMode.FULL_ORBIT,
                    lineOpacity = 0.5f,
                ),
                SpaceObjectType.WEATHER to SatelliteTypeSettings(
                    visible = true,
                    trajectoryMode = TrajectoryMode.FULL_ORBIT,
                    lineOpacity = 0.5f,
                ),
            )
    }
}
