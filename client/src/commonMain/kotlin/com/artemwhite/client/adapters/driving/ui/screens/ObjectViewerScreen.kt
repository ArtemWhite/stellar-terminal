package com.artemwhite.client.adapters.driving.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.core.application.toUiState
import com.artemwhite.client.core.domain.model.SpaceObject
import com.artemwhite.client.adapters.driving.ui.components.EmptyPanel
import com.artemwhite.client.adapters.driving.ui.components.ErrorPanel
import com.artemwhite.client.adapters.driving.ui.components.HudButton
import com.artemwhite.client.adapters.driving.ui.components.LoadingPanel
import com.artemwhite.client.adapters.driving.ui.components.ObjectModelViewer
import com.artemwhite.client.adapters.driving.ui.theme.MapBackground

/**
 * Полноэкранный 3D-просмотрщик объекта (§7/§8, маршрут `viewer/{objectId}`). Открывается
 * кнопкой «Подробнее» со страницы объекта. Загружает только сам объект (без пролётов/NASA).
 */
@Composable
fun ObjectViewerScreen(
    objectId: String,
    container: AppDependencies,
    onBack: () -> Unit,
) {
    var retry by remember { mutableStateOf(0) }
    val objectState by produceState<UiState<SpaceObject>>(initialValue = UiState.Loading, objectId, retry) {
        value = UiState.Loading
        value = container.catalogGateway.get(objectId).toUiState()
    }

    Box(Modifier.fillMaxSize().background(MapBackground)) {
        when (val obj = objectState) {
            is UiState.Loading -> LoadingPanel()
            is UiState.Error -> ErrorPanel(obj.message, onRetry = { retry++ })
            is UiState.Empty -> EmptyPanel("Объект не найден")
            is UiState.Success -> {
                val o = obj.data
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HudButton("← Назад", onBack)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = o.name.uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    ObjectModelViewer(
                        obj = o,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        interactive = true,
                    )
                }
            }
        }
    }
}
