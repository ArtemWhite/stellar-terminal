package com.artemwhite.client.adapters.driving.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.theme.GitSTextDim
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.core.domain.satellite.spaceObjectType
import com.artemwhite.client.core.domain.satellite3d.SatelliteModelRegistry
import com.artemwhite.client.core.domain.viewer.ObjectViewerRegistry

/**
 * 3D-слот страницы объекта (§7/§8/§9.2): для спутников/станций — интерактивная процедурная
 * модель (кешируется по id), для прочих типов — процедурный просмотрщик по регистру
 * [ObjectViewerRenderers] (модель строится детерминированно по id и кешируется). Для категорий
 * без рендера — нейтральная заглушка. Генерация модели — в `core/domain/viewer`; здесь только
 * выбор по регистру и кеш (без if/switch по типу).
 */
@Composable
fun ObjectModelViewer(
    obj: SpaceObject,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    if (obj.category == ObjectCategory.SATELLITE) {
        val type = obj.spaceObjectType()
        val model = remember(obj.id) { SatelliteModelRegistry.build(type, obj.id, obj.name) }
        SatelliteModelViewer(model = model, accentColor = type.color(), modifier = modifier, interactive = interactive)
    } else {
        val renderer = ObjectViewerRenderers.rendererFor(obj.category)
        if (renderer == null) {
            ViewerStub(modifier)
        } else {
            val model = remember(obj.id, obj.category) { ObjectViewerRegistry.build(obj) }
            renderer(model, obj.category.color(), modifier, interactive)
        }
    }
}

/** Нейтральная заглушка для типов без 3D-просмотрщика (вместо старой мини-карты). */
@Composable
fun ViewerStub(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "ПРОЦЕДУРНАЯ ВИЗУАЛИЗАЦИЯ",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                color = GitSTextDim,
            )
            Text(
                text = "3D-МОДЕЛЬ НЕДОСТУПНА ДЛЯ ЭТОГО ТИПА",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = GitSTextDim.copy(alpha = 0.7f),
            )
        }
    }
}
