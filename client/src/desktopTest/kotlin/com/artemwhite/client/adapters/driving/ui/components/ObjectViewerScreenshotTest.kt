package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.Density
import com.artemwhite.client.adapters.driving.ui.theme.GitSBgDeep
import com.artemwhite.client.adapters.driving.ui.theme.OrbitWatchTheme
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.OrbitalElements
import com.artemwhite.client.core.domain.model.SourceType
import com.artemwhite.client.core.domain.model.SpaceObject
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Генератор скриншотов процедурных просмотрщиков (§9.2): рендерит реальный [ObjectModelViewer]
 * для каждого не-спутникового типа без окна (offscreen `renderComposeScene`) и пишет PNG в
 * `build/screenshots/viewer_<category>.png`.
 */
class ObjectViewerScreenshotTest {

    @Test
    fun generateViewerScreenshots() {
        val outDir = File("build/screenshots")
        for (category in VIEWER_CATEGORIES) {
            val o = obj("viewer-${category.name.lowercase()}", category)
            render(640, 520) {
                OrbitWatchTheme {
                    Box(Modifier.fillMaxSize().background(GitSBgDeep)) {
                        ObjectModelViewer(o, Modifier.fillMaxSize(), interactive = false)
                    }
                }
            }.writePng(File(outDir, "viewer_${category.name.lowercase()}.png"))
        }
        assertTrue(File(outDir, "viewer_star.png").length() > 0, "no star screenshot")
        assertTrue(File(outDir, "viewer_galaxy.png").length() > 0, "no galaxy screenshot")
        assertTrue(File(outDir, "viewer_comet.png").length() > 0, "no comet screenshot")
    }

    private fun render(width: Int, height: Int, content: @Composable () -> Unit): Image =
        renderComposeScene(width = width, height = height, density = Density(1f), content = content)

    private fun Image.writePng(file: File) {
        val data = encodeToData(EncodedImageFormat.PNG) ?: error("PNG encode failed for $file")
        file.parentFile.mkdirs()
        file.writeBytes(data.bytes)
    }

    private fun obj(id: String, category: ObjectCategory): SpaceObject =
        SpaceObject(
            id = id,
            name = "Object $id",
            category = category,
            description = "",
            sourceId = "test",
            sourceType = SourceType.MANUAL,
            status = ObjectStatus.ACTIVE,
            createdAt = "",
            updatedAt = "",
            orbitalElements = OrbitalElements(periodDays = 5.0),
        )

    private companion object {
        val VIEWER_CATEGORIES = listOf(
            ObjectCategory.EXOPLANET,
            ObjectCategory.STAR,
            ObjectCategory.PLANET,
            ObjectCategory.MOON,
            ObjectCategory.NEBULA,
            ObjectCategory.GALAXY,
            ObjectCategory.ASTEROID,
            ObjectCategory.COMET,
        )
    }
}
