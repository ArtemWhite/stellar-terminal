package com.artemwhite.client.adapters.driving.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.common.label
import com.artemwhite.client.adapters.driving.ui.components.EmptyPanel
import com.artemwhite.client.adapters.driving.ui.components.ErrorPanel
import com.artemwhite.client.adapters.driving.ui.components.GlowText
import com.artemwhite.client.adapters.driving.ui.components.HudButton
import com.artemwhite.client.adapters.driving.ui.components.LoadingPanel
import com.artemwhite.client.adapters.driving.ui.components.MatrixBackdrop
import com.artemwhite.client.adapters.driving.ui.components.StatusChip
import com.artemwhite.client.adapters.driving.ui.components.TerminalPanel
import com.artemwhite.client.adapters.driving.ui.favorites.FavoritesViewModel
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger

@Composable
fun FavoritesScreen(
    container: AppDependencies,
    onBack: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val viewModel: FavoritesViewModel = viewModel {
        FavoritesViewModel(container.favoritesGateway, container.session)
    }
    val state by viewModel.state.collectAsState()
    val removeAction by viewModel.removeAction.collectAsState()
    val settings by container.settingsController.settings.collectAsState()

    // Объект, удаление которого ждёт подтверждения (необратимое действие).
    var pendingRemove by remember { mutableStateOf<Favorite?>(null) }

    Box(Modifier.fillMaxSize()) {
        MatrixBackdrop(effects = settings.backgroundEffects, modifier = Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudButton("← Назад", onBack)
            }
            GlowText(
                "ИЗБРАННОЕ",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            when (val s = removeAction) {
                is SubmitState.Failed -> Text(
                    text = s.message,
                    color = EvaDanger,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                else -> {}
            }

            if (!viewModel.isLoggedIn) {
                ErrorPanel("Войдите в аккаунт, чтобы видеть избранное", onRetry = onOpenLogin)
            } else {
                when (val ui = state) {
                    is UiState.Loading -> LoadingPanel()
                    is UiState.Error -> ErrorPanel(ui.message, onRetry = viewModel::refresh)
                    is UiState.Empty -> EmptyPanel("В избранном пока пусто")
                    is UiState.Success -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ui.data, key = { it.objectId }) { fav ->
                            FavoriteRow(fav, onOpen = { onOpenDetail(fav.objectId) }) { pendingRemove = fav }
                        }
                    }
                }
            }
        }
    }

    // Подтверждение перед необратимым действием (удаление из избранного).
    pendingRemove?.let { fav ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("Удалить из избранного?") },
            text = { Text("Объект «${fav.name}» будет удалён из избранного.") },
            confirmButton = {
                HudButton(
                    text = "Удалить",
                    accent = EvaDanger,
                    onClick = {
                        viewModel.remove(fav.objectId)
                        pendingRemove = null
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) {
                    Text("Отмена")
                }
            },
        )
    }
}

@Composable
private fun FavoriteRow(fav: Favorite, onOpen: () -> Unit, onRemove: () -> Unit) {
    TerminalPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                Text(
                    text = fav.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                StatusChip(
                    label = fav.category.label(),
                    color = fav.category.color(),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            HudButton("Удалить", onRemove, accent = EvaDanger)
        }
    }
}
