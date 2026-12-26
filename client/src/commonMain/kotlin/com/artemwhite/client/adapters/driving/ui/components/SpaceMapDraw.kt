package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.core.domain.spacemap.Camera
import com.artemwhite.client.core.domain.spacemap.EARTH_RADIUS
import com.artemwhite.client.core.domain.spacemap.MOON_RING
import com.artemwhite.client.core.domain.spacemap.Marker
import com.artemwhite.client.core.domain.spacemap.MarkerKind
import com.artemwhite.client.core.domain.spacemap.SOLAR_BODIES
import com.artemwhite.client.core.domain.spacemap.ScreenGrid
import com.artemwhite.client.core.domain.spacemap.SpaceObjectIndex
import com.artemwhite.client.core.domain.spacemap.Vec3
import com.artemwhite.client.core.domain.spacemap.buildMarkers
import com.artemwhite.client.core.domain.spacemap.deterministicUnitVector
import com.artemwhite.client.core.domain.spacemap.earthWorld
import com.artemwhite.client.core.domain.spacemap.gridCellSize
import com.artemwhite.client.core.domain.spacemap.includedByFraction
import com.artemwhite.client.core.domain.spacemap.layerAlpha
import com.artemwhite.client.core.domain.spacemap.levelForZoom
import com.artemwhite.client.core.domain.spacemap.nearestHitMarker
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.spacemap.objectWorldPosition
import com.artemwhite.client.core.domain.spacemap.orbitPathWorld3
import com.artemwhite.client.core.domain.spacemap.ORBIT_SHELL_BASE
import com.artemwhite.client.core.domain.satellite.SatelliteTypeSettings
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite.TrajectoryMode
import com.artemwhite.client.core.domain.spacemap.proceduralUniverseMarkers
import com.artemwhite.client.core.domain.spacemap.project
import com.artemwhite.client.core.domain.spacemap.clipSegmentByEarth
import com.artemwhite.client.core.domain.spacemap.moonRingPath
import com.artemwhite.client.core.domain.spacemap.pointOccludedByEarth
import com.artemwhite.client.core.domain.spacemap.rotate
import com.artemwhite.client.core.domain.spacemap.satelliteOrbitPath3
import com.artemwhite.client.core.domain.spacemap.satelliteOrbitSpecFor
import com.artemwhite.client.core.domain.spacemap.solarBodyFor
import com.artemwhite.client.core.domain.satellite.spaceObjectType
import com.artemwhite.client.core.domain.spacemap.toMath
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.theme.EvaBrown
import com.artemwhite.client.adapters.driving.ui.theme.EvaCyan
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary
import com.artemwhite.client.adapters.driving.ui.theme.EvaText
import com.artemwhite.client.adapters.driving.ui.theme.EvaTextDim
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.MapBackground
import com.artemwhite.client.adapters.driving.ui.theme.SentryGrid
import com.artemwhite.client.adapters.driving.ui.theme.SentryOrbit
import com.artemwhite.client.adapters.driving.ui.theme.SentrySunCore
import com.artemwhite.client.adapters.driving.ui.theme.SentrySunHalo
import com.artemwhite.client.adapters.driving.ui.theme.SentryTrajectory
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/** Определяет, по какому объекту каталога пришёлся тап (ближайший видимый маркер). */
internal fun hitObjectId(
    offset: Offset,
    width: Float,
    height: Float,
    objects: List<SpaceObject>,
    days: Double,
    camera: Camera,
    objectFractions: Map<MarkerKind, Double> = emptyMap(),
    showAllSatellites: Boolean = false,
    visibleSatelliteIds: Set<String>? = null,
    stationReveal: Double = 1.0,
    satelliteRevealT: Double = 1.0,
    orbitShellBase: Double = ORBIT_SHELL_BASE,
): String? {
    val cx = width / 2f
    val cy = height / 2f
    val unit = min(width, height) / 2f
    if (unit <= 0f) return null
    val nx = (offset.x - cx) / unit
    val ny = (cy - offset.y) / unit

    // Спроецированные маркеры раскладываем по экранному гриду и проверяем только
    // соседние с тапом ячейки — вместо линейного скана всего списка.
    val grid = ScreenGrid(gridCellSize(width, height))
    // Заслонённые Землёй спутники не кликабельны (локальная карта Земли): те же пороги
    // earthDepth/earthScreenR, что и при отрисовке роя.
    val earthP = if (showAllSatellites) project(earthWorld(objects, days), camera) else null
    val earthScreenR = EARTH_RADIUS * camera.zoom
    for (m in buildMarkers(
        objects,
        days,
        camera,
        objectFractions = objectFractions,
        showAllSatellites = showAllSatellites,
        visibleSatelliteIds = visibleSatelliteIds,
        stationReveal = stationReveal,
        satelliteRevealT = satelliteRevealT,
        orbitShellBase = orbitShellBase,
    )) {
        if (m.objectId == null || m.alpha < 0.3) continue
        if (earthP != null) {
            val ddx = m.x - earthP.x
            val ddy = m.y - earthP.y
            if (pointOccludedByEarth(m.depth, earthP.depth, sqrt(ddx * ddx + ddy * ddy), earthScreenR)) continue
        }
        grid.insert(cx + m.x.toFloat() * unit, cy - m.y.toFloat() * unit, m)
    }

    val hit = nearestHitMarker(
        grid.markersNear(offset.x, offset.y, cellRadius = 1),
        nx.toDouble(),
        ny.toDouble(),
        unit,
    )
    return hit?.objectId
}

/** Минимальный экранный радиус «диска Земли» для тапа/ховера (пиксели). */
private const val EARTH_TAP_RADIUS_MIN = 16f

/** Максимальный экранный радиус «диска Земли» для тапа/ховера (пиксели). */
private const val EARTH_TAP_RADIUS_MAX = 48f

/** Экранный радиус диска Земли (px) для прицела «ENTER EARTH LOCAL MAP» на глобальной карте.
 *  Растёт с зумом (ближе к Земле — крупнее цель), но ограничен сверху/снизу, чтобы цель
 *  оставалась попадаемой и не перекрывала соседние тела. */
internal fun earthTapRadiusPx(zoom: Double, unit: Float): Float =
    (EARTH_RADIUS * zoom * unit).toFloat().coerceIn(EARTH_TAP_RADIUS_MIN, EARTH_TAP_RADIUS_MAX)

/** Рисует карту: фон-звёзды с параллаксом, виньетку, траектории, маркеры и подписи. */
internal fun DrawScope.drawSpaceMap(
    objects: List<SpaceObject>,
    days: Double,
    camera: Camera,
    focusObjectId: String?,
    selectedId: String?,
    pulse: Float,
    trajectoryTypes: Set<MarkerKind>,
    trajectoryCount: Int,
    filterCategories: Set<ObjectCategory>,
    filterStatus: ObjectStatus?,
    objectFractions: Map<MarkerKind, Double> = emptyMap(),
    showAllSatellites: Boolean = false,
    satelliteTypes: Map<SpaceObjectType, SatelliteTypeSettings> = emptyMap(),
    visibleSatelliteIds: Set<String>? = null,
    stationReveal: Double = 1.0,
    satelliteRevealT: Double = 1.0,
    orbitShellBase: Double = ORBIT_SHELL_BASE,
    reveal: Float = 1f,
    earthHover: Boolean = false,
    hoveredSatId: String? = null,
    labelFade: Map<String, Float> = emptyMap(),
    labelTargetsOut: MutableSet<String>? = null,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    // ПРИЧИНА ИСЧЕЗНОВЕНИЯ ОБЪЕКТОВ (исправлено в этой функции):
    // раньше маркеры пропадали в кластерах из-за трёх наложенных механизмов:
    // (а) коллапс плотных ячеек грида в один сгусток
    //     — при большом числе тел они схлопывались в одну точку;
    // (б) субпиксельное отсечение `if (rawR < 1f && !significant) continue` — при
    //     уменьшении окна (или масштаба) rawR падал ниже 1 px и «незначимые» объекты
    //     выбрасывались целиком;
    // (в) масштабирование свечения единицей размера `unit` — глоу схлопывался/раздувался
    //     вместе с окном и зумом. Теперь маркеры рисуются индивидуально, всегда видны
    //     (мин. 2 px), свечение имеет постоянный пиксельный радиус, а Солнце/планеты
    //     не гаснут ниже alpha 0.6 (см. minAlphaForKind).
    val cx = size.width / 2f
    val cy = size.height / 2f
    val unit = min(size.width, size.height) / 2f
    // Индекс каталога строится один раз на список объектов и раздаётся вниз по стеку
    // (траектории, маркеры, статус-фильтр, родительские планеты лун) вместо O(n²)-сканов.
    val index = SpaceObjectIndex.of(objects)

    // 1–4) Фон. Локальная карта Земли — чистый тёмно-синий фон без пятен/градиентов;
    // динамический фон «Матрица» перенесён на экраны списков, на картах его нет.
    if (showAllSatellites) {
        drawRect(MapBackground)
    } else {
        // 1) Фон.
        drawRect(MapBackground)

        // 2) Звёздная пыль с параллаксом (вращается вместе с камерой).
        for (i in 0 until 120) {
            val (ux, uy, uz) = deterministicUnitVector("bg$i")
            val r = Vec3(ux, uy, uz).rotate(camera.yaw, camera.pitch)
            val px = cx + r.x.toFloat() * size.width * 0.55f
            val py = cy - r.y.toFloat() * size.height * 0.55f
            val depth = ((r.z + 1.0) / 2.0).toFloat()
            val alpha = 0.10f + 0.45f * depth
            val color = when (i % 3) {
                0 -> EvaText
                1 -> EvaCyan
                else -> EvaSecondary
            }.copy(alpha = alpha)
            drawCircle(color = color, radius = (0.6f + 1.3f * depth), center = Offset(px, py))
        }

        // 3) Едва заметная сетка.
        val gridStep = 44.dp.toPx()
        val gridColor = SentryGrid.copy(alpha = 0.05f)
        var gx = 0f
        while (gx < size.width) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), 1.dp.toPx())
            gx += gridStep
        }
        var gy = 0f
        while (gy < size.height) {
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx())
            gy += gridStep
        }
    }

    val level = levelForZoom(camera.zoom)
    val solarAlpha = layerAlpha(MarkerKind.PLANET, level.toFloat()).toFloat()

    // 4.5) Локальная карта Земли: каркас планеты (реальные береговые линии, корона, сетка)
    // и тонкая циановая оболочка орбит — вместо старого оранжевого бублика и коричневых шаров.
    if (showAllSatellites) {
        val earthPos = earthWorld(objects, days, index)
        drawLocalEarthWireframe(earthPos, camera, CoastlinesData.rings, cx, cy, unit, reveal)
    }

    // 5) Траектории выбранных типов тел (число ограничено траекторией пользователя).
    // Кольца «массовых» тел (астероиды/кометы/луны) рисуются только для объектов,
    // оставшихся после процентного ползунка, чтобы орбиты не висели без своих точек.
    // На локальной карте Земли не рисуем не-Earth тела поверх Земли/роя.
    if (!showAllSatellites && solarAlpha > 0.02f && trajectoryTypes.isNotEmpty() && trajectoryCount > 0) {
        val earthPos = earthWorld(objects, days, index)
        var drawn = 0

        if (MarkerKind.PLANET in trajectoryTypes) {
            for (body in SOLAR_BODIES) {
                val orbit = body.orbit ?: continue
                if (drawn >= trajectoryCount) break
                drawRing(orbitPathWorld3(orbit), camera, SentryOrbit, 0.10f * solarAlpha, 3.dp.toPx(), cx, cy, unit)
                drawRing(orbitPathWorld3(orbit), camera, SentryOrbit, 0.55f * solarAlpha, 1.dp.toPx(), cx, cy, unit)
                drawn++
            }
        }
        val astEnabled = MarkerKind.ASTEROID in trajectoryTypes
        val cometEnabled = MarkerKind.COMET in trajectoryTypes
        if (astEnabled || cometEnabled) {
            for (obj in objects) {
                if (drawn >= trajectoryCount) break
                val ok = (obj.category == ObjectCategory.ASTEROID && astEnabled) ||
                    (obj.category == ObjectCategory.COMET && cometEnabled)
                if (!ok) continue
                if (!includedByFraction(obj, objectFractions, focusObjectId)) continue
                val orbit = obj.orbitalElements?.toMath() ?: continue
                val color = if (obj.category == ObjectCategory.ASTEROID) EvaBrown else SentryTrajectory
                drawRing(orbitPathWorld3(orbit), camera, color, 0.16f * solarAlpha, 1.dp.toPx(), cx, cy, unit)
                drawn++
            }
        }
        if (MarkerKind.MOON in trajectoryTypes) {
            for (obj in objects) {
                if (drawn >= trajectoryCount) break
                if (obj.category != ObjectCategory.MOON) continue
                if (!includedByFraction(obj, objectFractions, focusObjectId)) continue
                val parent = obj.parentObjectId?.let { pid -> index.byId[pid] }
                val parentPos = parent?.let { objectWorldPosition(it, objects, days, index) } ?: earthPos
                drawRing(moonRingPath(parentPos, MOON_RING), camera, EvaCyan, 0.4f * solarAlpha, 1.dp.toPx(), cx, cy, unit)
                drawn++
            }
        }
    }

    // 5b) Траектории спутников локальной карты Земли — по независимым настройкам типов.
    // Реальные орбиты — тонкие сплошные со свечением; процедурные (SIM) — пунктирные.
    // При большом числе орбит линии автозатемняются, чтобы рой не сливался в слепящий клубок.
    if (showAllSatellites && solarAlpha > 0.02f) {
        val earthPos = earthWorld(objects, days, index)
        for (type in SpaceObjectType.entries) {
            val s = satelliteTypes[type] ?: SatelliteTypeSettings()
            if (s.trajectoryMode == TrajectoryMode.NONE) continue
            val color = type.color()
            val orbitObjects = objects.filter { obj ->
                obj.category == ObjectCategory.SATELLITE &&
                    obj.spaceObjectType() == type &&
                    (visibleSatelliteIds == null || obj.id in visibleSatelliteIds) &&
                    (s.trajectoryMode != TrajectoryMode.SELECTED_ONLY || obj.id == selectedId)
            }
            val dim = autoOrbitDim(orbitObjects.size)
            for (obj in orbitObjects) {
                val spec = satelliteOrbitSpecFor(obj, orbitShellBase)
                if (s.trajectoryMode == TrajectoryMode.TAIL) {
                    drawSatelliteTail(spec, days, earthPos, camera, color, s.lineOpacity * dim, solarAlpha, cx, cy, unit)
                } else {
                    drawSatelliteOrbit(spec, earthPos, camera, color, s.lineOpacity * dim, solarAlpha, cx, cy, unit)
                }
            }
        }
    }

    // 5.1) Траектория выделенного объекта — яркая подсветка.
    if (selectedId != null) {
        val sel = index.byId[selectedId]
        val orbit = sel?.orbitalElements?.toMath() ?: sel?.let { solarBodyFor(it)?.orbit }
        when (sel?.category) {
            ObjectCategory.PLANET, ObjectCategory.ASTEROID, ObjectCategory.COMET ->
                orbit?.let { drawRing(orbitPathWorld3(it), camera, EvaDanger, 0.95f, 2.5.dp.toPx(), cx, cy, unit) }
            ObjectCategory.SATELLITE -> {
                val selEarth = earthWorld(objects, days, index)
                drawRingClipped(
                    satelliteOrbitPath3(satelliteOrbitSpecFor(sel, orbitShellBase), selEarth),
                    camera, selEarth, EvaDanger, 0.95f, 2.dp.toPx(), cx, cy, unit,
                )
            }
            ObjectCategory.MOON -> {
                val parent = sel.parentObjectId?.let { pid -> index.byId[pid] }
                val parentPos = parent?.let { objectWorldPosition(it, objects, days, index) } ?: earthWorld(objects, days, index)
                drawRing(moonRingPath(parentPos, MOON_RING), camera, EvaDanger, 0.95f, 2.dp.toPx(), cx, cy, unit)
            }
            else -> {}
        }
    }

    // 5.5) Процедурные тела дальнего космоса (без названий) — наполняют вселенную при отдалении.
    // На локальной карте Земли не рисуем (там фон — Земля и рой, а не далёкий космос).
    if (!showAllSatellites) {
        for (m in proceduralUniverseMarkers(camera).sortedBy { it.depth }) {
            if (m.alpha <= 0.03) continue
            val a = m.alpha.toFloat()
            val px = cx + m.x.toFloat() * unit
            val py = cy - m.y.toFloat() * unit
            val baseR = (m.radius.toFloat() * unit).coerceAtLeast(1.5f)
            val color = m.category.color()
            if (m.kind == MarkerKind.NEBULA || m.kind == MarkerKind.GALAXY) {
                // Туманности/галактики — мягкие размытые пятна.
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.35f * a), color.copy(alpha = 0f)),
                        center = Offset(px, py),
                        radius = baseR * 6f,
                    ),
                    radius = baseR * 6f,
                    center = Offset(px, py),
                )
            } else {
                drawCircle(color.copy(alpha = a), radius = baseR, center = Offset(px, py))
            }
        }
    }

    // 6) Маркеры (от дальних к ближним), с экранным гридом.
    val cellSize = gridCellSize(size.width, size.height)
    val grid = ScreenGrid(cellSize)
    // Запас вокруг холста, чтобы свечение маркеров у края не обрезалось резко.
    val margin = cellSize * 2f
    // Спутники собираем отдельно — рой рисуется батч-проходом, а не индивидуальными
    // квадратами (старый код удалён). Прочие маркеры — в экранный грид.
    val satellites = mutableListOf<Marker>()
    for (m in buildMarkers(
        objects,
        days,
        camera,
        focusObjectId,
        objectFractions,
        index,
        showAllSatellites,
        visibleSatelliteIds,
        stationReveal,
        satelliteRevealT,
        orbitShellBase,
    )) {
        if (m.alpha <= 0.02) continue
        if (showAllSatellites) {
            // Локальная карта Земли: рисуем только спутники/станции; Солнце, планеты, Луну,
            // астероиды, кометы и дальнее поле подавляем в слое видимости (не удаляя данные).
            if (m.kind == MarkerKind.SATELLITE) satellites.add(m)
            continue
        }
        if (m.kind == MarkerKind.SATELLITE) {
            satellites.add(m)
        } else {
            grid.insert(cx + m.x.toFloat() * unit, cy - m.y.toFloat() * unit, m)
        }
    }

    // Простой индивидуальный рендер: грид используется ТОЛЬКО для отсечения ячеек за
    // холстом (cellsInBounds), без кластерного схлопывания и субпиксельного отсечения.
    val markersToDraw = mutableListOf<Marker>()
    for (cell in grid.cellsInBounds(-margin, -margin, size.width + margin, size.height + margin)) {
        for (m in cell.markers) {
            if (markerVisibleByFilter(m, index, filterStatus, filterCategories)) markersToDraw.add(m)
        }
    }
    markersToDraw.sortBy { it.depth }

    // Антиперекрытие подписей: подпись занимает свои ячейки грида; если они уже заняты
    // другой подписью — подпись пропускается (плавный фейд в SpaceMap.kt уводит её к 0).
    val claimedLabelCells = HashSet<Long>()
    val visibleLabelIds = mutableSetOf<String>()
    for (m in markersToDraw) {
        val px = cx + m.x.toFloat() * unit
        val py = cy - m.y.toFloat() * unit
        // Всегда рисуем: минимальный читаемый размер 2 px, без сжатия по зуму и без
        // субпиксельного отсечения (см. комментарий-причину в начале функции).
        val baseR = (m.radius.toFloat() * unit).coerceAtLeast(2f)
        drawMarker(
            m, px, py, baseR, pulse, selectedId, focusObjectId, filterCategories,
            claimedLabelCells, cellSize, labelFade, visibleLabelIds, textMeasurer, labelStyle,
        )
    }
    labelTargetsOut?.let { out -> out.clear(); out.addAll(visibleLabelIds) }

    // Рой спутников — отдельным батч-проходом поверх маркеров (станции сверху).
    if (satellites.isNotEmpty()) {
        drawSatelliteSwarm(
            satellites = satellites,
            camera = camera,
            earth = earthWorld(objects, days, index),
            cx = cx,
            cy = cy,
            unit = unit,
            showLocalEarth = showAllSatellites,
            pulse = pulse,
            index = index,
            filterStatus = filterStatus,
            filterCategories = filterCategories,
            selectedId = selectedId,
            focusObjectId = focusObjectId,
            hoveredSatId = hoveredSatId,
            textMeasurer = textMeasurer,
            labelStyle = labelStyle,
        )
    }

    // 7) Прицел «ENTER EARTH LOCAL MAP» — при наведении курсора на диск Земли (глобальная карта).
    if (earthHover && !showAllSatellites) {
        val ep = project(earthWorld(objects, days, index), camera)
        val ex = cx + ep.x.toFloat() * unit
        val ey = cy - ep.y.toFloat() * unit
        val r = earthTapRadiusPx(camera.zoom, unit)
        drawCircle(GitSCyan.copy(alpha = 0.9f), radius = r, center = Offset(ex, ey), style = Stroke(1.dp.toPx()))
        drawCircle(GitSCyan.copy(alpha = 0.22f), radius = r * 0.55f, center = Offset(ex, ey), style = Stroke(1.dp.toPx()))
        val tick = 6f
        drawLine(GitSCyan.copy(alpha = 0.6f), Offset(ex - r - tick, ey), Offset(ex - r + tick, ey), 1.dp.toPx())
        drawLine(GitSCyan.copy(alpha = 0.6f), Offset(ex + r - tick, ey), Offset(ex + r + tick, ey), 1.dp.toPx())
        drawLine(GitSCyan.copy(alpha = 0.6f), Offset(ex, ey - r - tick), Offset(ex, ey - r + tick), 1.dp.toPx())
        drawLine(GitSCyan.copy(alpha = 0.6f), Offset(ex, ey + r - tick), Offset(ex, ey + r + tick), 1.dp.toPx())
        val layout = textMeasurer.measure(
            text = AnnotatedString("ENTER EARTH LOCAL MAP"),
            style = labelStyle.copy(color = GitSCyan, letterSpacing = 1.sp),
        )
        drawText(layout, topLeft = Offset(ex - layout.size.width / 2f, ey + r + 12f))
    }
}

/** Постоянный пиксельный радиус глоу планет/тел (не зависит от окна/зума). */
private const val PLANET_HALO_PX = 8f

/** Постоянный пиксельный радиус радиального глоу Солнца (не зависит от окна/зума). */
private const val SUN_HALO_PX = 22f

/** Фильтр отображения (статус + категории) для маркера; статус берётся из индекса за O(1). */
internal fun markerVisibleByFilter(
    m: Marker,
    index: SpaceObjectIndex,
    filterStatus: ObjectStatus?,
    filterCategories: Set<ObjectCategory>,
): Boolean {
    if (filterStatus != null) {
        val st = m.objectId?.let { id -> index.byId[id]?.status }
        if (st != null && st != filterStatus) return false
    }
    val isBig = m.kind == MarkerKind.SUN || m.kind == MarkerKind.PLANET
    val isFiltered = filterCategories.isNotEmpty() && m.category !in filterCategories
    return !(isFiltered && !isBig) // маленькие тела не из выбранных категорий — скрыть
}

/** Рисует один маркер (ядро + свечение + ретикул + подпись), как в прежнем цикле. */
private fun DrawScope.drawMarker(
    m: Marker,
    px: Float,
    py: Float,
    baseR: Float,
    pulse: Float,
    selectedId: String?,
    focusObjectId: String?,
    filterCategories: Set<ObjectCategory>,
    claimedLabelCells: MutableSet<Long>,
    cellSize: Float,
    labelFade: Map<String, Float>,
    visibleLabelIds: MutableSet<String>?,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val isBig = m.kind == MarkerKind.SUN || m.kind == MarkerKind.PLANET
    val gray = isBig && filterCategories.isNotEmpty() && m.category !in filterCategories
    val color = if (gray) EvaTextDim else m.category.color()
    val a = m.alpha.toFloat()

    if (gray) {
        drawCircle(color.copy(alpha = 0.4f * a), radius = baseR, center = Offset(px, py))
    } else if (m.kind == MarkerKind.SUN) {
        // Солнце — радиальное свечение постоянного пиксельного радиуса.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(SentrySunCore.copy(alpha = 0.9f * a), SentrySunHalo.copy(alpha = 0.28f * a), Color.Transparent),
                center = Offset(px, py),
                radius = SUN_HALO_PX,
            ),
            radius = SUN_HALO_PX,
            center = Offset(px, py),
        )
        drawCircle(SentrySunCore.copy(alpha = a), radius = baseR, center = Offset(px, py))
    } else {
        drawCircle(color.copy(alpha = 0.12f * a), radius = PLANET_HALO_PX, center = Offset(px, py))
        drawCircle(color.copy(alpha = a), radius = baseR, center = Offset(px, py))
        if (m.kind == MarkerKind.PLANET || m.kind == MarkerKind.MOON) {
            drawCircle(color.copy(alpha = 0.7f * a), radius = baseR * 1.7f, center = Offset(px, py), style = Stroke(1.dp.toPx()))
        }
    }

    // Ретикул выделения: красное кольцо + риски + пульс.
    if (m.objectId == selectedId || m.objectId == focusObjectId) {
        drawReticle(px, py, baseR, pulse)
    }

    // Подписи — только у значимых тел и выбранного; видимость решает антиперекрытие по
    // экранному гриду (без порога alpha/зума — вместо мгновенного «попа» плавный фейд).
    if (m.label.isNotBlank() && shouldLabel(m, selectedId, focusObjectId)) {
        val labelColor = if (m.objectId == selectedId || m.objectId == focusObjectId) EvaDanger else color.copy(alpha = a)
        val labelX = px + baseR + 4f
        val labelY = py - labelStyle.fontSize.value / 2f
        // drawText падает с «maxWidth must be >= minWidth», если подпись уходит за
        // правый/нижний край холста: textLayoutConstraints вычитает topLeft из размера
        // холста и получает отрицательную max-ширину/высоту. Такие подписи всё равно
        // не видны — пропускаем их.
        if (labelX < size.width && labelY < size.height) {
            val layout = textMeasurer.measure(m.label, labelStyle)
            val w = layout.size.width.toFloat()
            val h = layout.size.height.toFloat()
            val keys = labelCellKeys(labelX, labelY, w, h, cellSize)
            // Ячейка уже занята другой подписью — пропускаем (фейд уводит подпись к 0).
            if (keys.none { it in claimedLabelCells }) {
                keys.forEach { claimedLabelCells.add(it) }
                m.objectId?.let { visibleLabelIds?.add(it) }
                val fade = labelFade[m.objectId ?: ""] ?: 1f
                drawText(
                    textMeasurer = textMeasurer,
                    text = m.label,
                    topLeft = Offset(labelX, labelY),
                    style = labelStyle.copy(color = labelColor.copy(alpha = labelColor.alpha * fade)),
                )
            }
        }
    }
}

/** Ключи ячеек грида, занимаемых подписью в прямоугольнике (x,y,w,h), для антиперекрытия. */
private fun labelCellKeys(x: Float, y: Float, w: Float, h: Float, cellSize: Float): List<Long> {
    if (cellSize <= 0f) return emptyList()
    val c0 = floor(x / cellSize).toInt()
    val c1 = floor((x + w) / cellSize).toInt()
    val r0 = floor(y / cellSize).toInt()
    val r1 = floor((y + h) / cellSize).toInt()
    val out = mutableListOf<Long>()
    for (c in c0..c1) {
        for (r in r0..r1) {
            out.add((c.toLong() shl 32) or (r.toLong() and 0xFFFFFFFFL))
        }
    }
    return out
}

internal fun DrawScope.drawRing(
    pts: List<Vec3>,
    camera: Camera,
    color: Color,
    alpha: Float,
    strokeWidth: Float,
    cx: Float,
    cy: Float,
    unit: Float,
) {
    if (pts.size < 2) return
    for (i in pts.indices) {
        val a = pts[i]
        val b = pts[(i + 1) % pts.size]
        val na = project(a, camera)
        val nb = project(b, camera)
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(cx + na.x.toFloat() * unit, cy - na.y.toFloat() * unit),
            end = Offset(cx + nb.x.toFloat() * unit, cy - nb.y.toFloat() * unit),
            strokeWidth = strokeWidth,
        )
    }
}

/** Кольцо (точки в мировых координатах), обрезанное непрозрачным диском Земли: рисуем
 *  только видимые под-отрезки — часть орбиты позади Земли не просвечивает сквозь тело. */
internal fun DrawScope.drawRingClipped(
    pts: List<Vec3>,
    camera: Camera,
    earth: Vec3,
    color: Color,
    alpha: Float,
    strokeWidth: Float,
    cx: Float,
    cy: Float,
    unit: Float,
) {
    if (pts.size < 2) return
    for (i in pts.indices) {
        val a = pts[i]
        val b = pts[(i + 1) % pts.size]
        for ((va, vb) in clipSegmentByEarth(a, b, camera, earth)) {
            val na = project(va, camera)
            val nb = project(vb, camera)
            drawLine(
                color = color.copy(alpha = alpha),
                start = Offset(cx + na.x.toFloat() * unit, cy - na.y.toFloat() * unit),
                end = Offset(cx + nb.x.toFloat() * unit, cy - nb.y.toFloat() * unit),
                strokeWidth = strokeWidth,
            )
        }
    }
}

internal fun shouldLabel(m: Marker, selectedId: String?, focusId: String?): Boolean =
    m.objectId == selectedId || m.objectId == focusId ||
        m.kind == MarkerKind.SUN || m.kind == MarkerKind.PLANET ||
        m.kind == MarkerKind.MOON ||
        (m.kind == MarkerKind.SATELLITE && m.spaceType == SpaceObjectType.STATION) ||
        m.kind == MarkerKind.NEBULA || m.kind == MarkerKind.GALAXY

internal fun DrawScope.drawReticle(px: Float, py: Float, baseR: Float, pulse: Float) {
    val ring = baseR * (2.4f + 0.4f * pulse)
    drawCircle(EvaDanger, radius = ring, center = Offset(px, py), style = Stroke(1.5.dp.toPx()))
    val tick = baseR * 3.4f
    val inner = baseR * 2.0f
    val w = 1.5.dp.toPx()
    drawLine(EvaDanger, Offset(px - tick, py), Offset(px - inner, py), w)
    drawLine(EvaDanger, Offset(px + tick, py), Offset(px + inner, py), w)
    drawLine(EvaDanger, Offset(px, py - tick), Offset(px, py - inner), w)
    drawLine(EvaDanger, Offset(px, py + tick), Offset(px, py + inner), w)
}

