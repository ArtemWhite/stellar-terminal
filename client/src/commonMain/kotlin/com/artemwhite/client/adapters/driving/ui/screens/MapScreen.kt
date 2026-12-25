package com.artemwhite.client.adapters.driving.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.adapters.driving.ui.components.EmptyPanel
import com.artemwhite.client.adapters.driving.ui.components.ErrorPanel
import com.artemwhite.client.adapters.driving.ui.components.GlowText
import com.artemwhite.client.adapters.driving.ui.components.HudButton
import com.artemwhite.client.adapters.driving.ui.components.HudHeaderTag
import com.artemwhite.client.adapters.driving.ui.components.HudPanel
import com.artemwhite.client.adapters.driving.ui.components.LoadingPanel
import com.artemwhite.client.adapters.driving.ui.components.SpaceMap
import com.artemwhite.client.adapters.driving.ui.map.MapViewModel
import com.artemwhite.client.adapters.driving.ui.theme.GitSBg
import com.artemwhite.client.adapters.driving.ui.theme.GitSBgDeep
import com.artemwhite.client.adapters.driving.ui.theme.GitSTextDim

/** Экран карты: псевдо-3D «SENTRY» — Солнечная система → Галактика → Вселенная.
 *  [localEarth] — локальная карта Земли: та же схема отображения, но с центром на Земле
 *  и со всеми спутниками (включая низкоорбитальные). */
@Composable
fun MapScreen(
    container: AppDependencies,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    focusObjectId: String? = null,
    localEarth: Boolean = false,
    onOpenLocalEarth: (() -> Unit)? = null,
) {
    val viewModel: MapViewModel = viewModel { MapViewModel(container.catalogGateway) }
    val state by viewModel.objects.collectAsState()
    val settings by container.settingsController.settings.collectAsState()
    // Счётчик запроса на выход из локальной карты: инкремент запускает зеркальную анимацию
    // выхода в SpaceMap, а по её завершении — навигацию назад (onExitComplete).
    var exitTrigger by remember { mutableStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GitSBg, GitSBgDeep))),
    ) {
        HudPanel(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HudButton("← Назад", { if (localEarth) exitTrigger++ else onBack() })
                Spacer(Modifier.width(12.dp))
                GlowText("SENTRY", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(10.dp))
                HudHeaderTag(if (localEarth) "EARTH LOCAL MAP" else "HELIO MAP")
            }
            Text(
                text = if (localEarth) "SRC · TRACKED · PLOTTED · ACTIVE · EARTH LOCAL · UTC 2026-12-14"
                else "SRC · TRACKED · PLOTTED · ACTIVE · UTC 2026-12-14",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = GitSTextDim,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        when (val ui = state) {
            is UiState.Loading -> LoadingPanel()
            is UiState.Error -> ErrorPanel(ui.message, onRetry = viewModel::refresh)
            is UiState.Empty -> SpaceMap(
                objects = emptyList(),
                modifier = Modifier.fillMaxSize(),
                settings = settings,
                onSettingsChange = container.settingsController::update,
            )
            is UiState.Success -> SpaceMap(
                objects = ui.data,
                modifier = Modifier.fillMaxSize(),
                focusObjectId = focusObjectId,
                showAllSatellites = localEarth,
                focusEarth = localEarth,
                onOpenLocalEarth = onOpenLocalEarth,
                onOpenDetail = onOpenDetail,
                settings = settings,
                onSettingsChange = container.settingsController::update,
                exitTrigger = exitTrigger,
                onExitComplete = onBack,
            )
        }
    }
}
