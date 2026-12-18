package com.artemwhite.client.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.artemwhite.client.core.UiState
import com.artemwhite.client.di.AppContainer
import com.artemwhite.client.ui.components.EmptyPanel
import com.artemwhite.client.ui.components.ErrorPanel
import com.artemwhite.client.ui.components.GlowText
import com.artemwhite.client.ui.components.HudButton
import com.artemwhite.client.ui.components.HudHeaderTag
import com.artemwhite.client.ui.components.LoadingPanel
import com.artemwhite.client.ui.components.SpaceMap
import com.artemwhite.client.ui.map.MapViewModel
import com.artemwhite.client.ui.theme.EvaBackgroundDark
import com.artemwhite.client.ui.theme.EvaTextDim

/** Экран карты: псевдо-3D «SENTRY» — Солнечная система → Галактика → Вселенная. */
@Composable
fun MapScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    focusObjectId: String? = null,
) {
    val viewModel: MapViewModel = viewModel { MapViewModel(container.catalogRepository) }
    val state by viewModel.objects.collectAsState()

    Column(Modifier.fillMaxSize().background(EvaBackgroundDark)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HudButton("← Назад", onBack)
                Spacer(Modifier.width(12.dp))
                GlowText("SENTRY", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(10.dp))
                HudHeaderTag("HELIO MAP")
            }
            Text(
                text = "SRC · TRACKED · PLOTTED · ACTIVE · UTC 2026-12-14",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = EvaTextDim,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        when (val ui = state) {
            is UiState.Loading -> LoadingPanel()
            is UiState.Error -> ErrorPanel(ui.message, onRetry = viewModel::refresh)
            is UiState.Empty -> SpaceMap(objects = emptyList(), modifier = Modifier.fillMaxSize())
            is UiState.Success -> SpaceMap(
                objects = ui.data,
                modifier = Modifier.fillMaxSize(),
                focusObjectId = focusObjectId,
                onOpenDetail = onOpenDetail,
            )
        }
    }
}
