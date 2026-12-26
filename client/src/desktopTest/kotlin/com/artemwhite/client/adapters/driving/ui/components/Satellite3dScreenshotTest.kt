package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.Density
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.theme.GitSBgDeep
import com.artemwhite.client.adapters.driving.ui.theme.OrbitWatchTheme
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite3d.SatelliteModelRegistry
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Генератор скриншотов процедурных 3D-моделей (§9.1): рендерит реальный [SatelliteModelViewer]
 * без окна (offscreen `renderComposeScene`) и пишет PNG в `build/screenshots/`.
 *  - `type_*.png` — один тип спутника, два id рядом (одинаковый силуэт, разные опциональные модули);
 *  - `station_vs_satellite.png` — станция рядом со спутником в общем масштабе (сравнение размера).
 */
class Satellite3dScreenshotTest {

    @Test
    fun generateModelScreenshots() {
        val outDir = File("build/screenshots")

        // (a) один тип → два id рядом: вариация опциональных модулей по seed.
        for (type in SATELLITE_TYPES) {
            val a = SatelliteModelRegistry.build(type, "${type.name}-1", "SAT")
            val b = SatelliteModelRegistry.build(type, "${type.name}-2", "SAT")
            render(1040, 520) {
                OrbitWatchTheme {
                    Row(Modifier.fillMaxSize().background(GitSBgDeep)) {
                        SatelliteModelViewer(a, type.color(), Modifier.weight(1f).fillMaxHeight(), interactive = false, autoRotate = false)
                        SatelliteModelViewer(b, type.color(), Modifier.weight(1f).fillMaxHeight(), interactive = false, autoRotate = false)
                    }
                }
            }.writePng(File(outDir, "type_${type.name.lowercase()}.png"))
        }

        // (b) станция рядом со спутником в одном масштабе — станция «несколько раз больше».
        val station = SatelliteModelRegistry.build(SpaceObjectType.STATION, "iss", "ISS")
        val sat = SatelliteModelRegistry.build(SpaceObjectType.GEO, "geo-1", "GEO")
        val sharedScale = 0.72 / station.maxRadius
        render(1040, 520) {
            OrbitWatchTheme {
                Row(Modifier.fillMaxSize().background(GitSBgDeep)) {
                    SatelliteModelViewer(station, SpaceObjectType.STATION.color(), Modifier.weight(1f).fillMaxHeight(), interactive = false, autoRotate = false, fixedScale = sharedScale)
                    SatelliteModelViewer(sat, SpaceObjectType.GEO.color(), Modifier.weight(1f).fillMaxHeight(), interactive = false, autoRotate = false, fixedScale = sharedScale)
                }
            }
        }.writePng(File(outDir, "station_vs_satellite.png"))

        assertTrue(File(outDir, "type_starlink.png").length() > 0, "no starlink screenshot")
        assertTrue(File(outDir, "station_vs_satellite.png").length() > 0, "no size-comparison screenshot")
    }

    private fun render(width: Int, height: Int, content: @Composable () -> Unit): Image =
        renderComposeScene(width = width, height = height, density = Density(1f), content = content)

    private fun Image.writePng(file: File) {
        val data = encodeToData(EncodedImageFormat.PNG) ?: error("PNG encode failed for $file")
        file.parentFile.mkdirs()
        file.writeBytes(data.bytes)
    }

    private companion object {
        val SATELLITE_TYPES = listOf(
            SpaceObjectType.STARLINK,
            SpaceObjectType.ONEWEB,
            SpaceObjectType.GNSS,
            SpaceObjectType.WEATHER,
            SpaceObjectType.GEO,
            SpaceObjectType.OTHER_SAT,
        )
    }
}
