package com.artemwhite.client.adapters.driving.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.core.domain.navigation.OpenSource
import com.artemwhite.client.core.domain.navigation.ObjectScreen
import com.artemwhite.client.core.domain.navigation.canOpenOnMap
import com.artemwhite.client.core.domain.navigation.isEarth
import com.artemwhite.client.core.domain.navigation.navigateToObject
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.common.displayLabel
import com.artemwhite.client.adapters.driving.ui.common.label
import com.artemwhite.client.adapters.driving.ui.components.EmptyPanel
import com.artemwhite.client.adapters.driving.ui.components.ErrorPanel
import com.artemwhite.client.adapters.driving.ui.components.GlowText
import com.artemwhite.client.adapters.driving.ui.components.HudButton
import com.artemwhite.client.adapters.driving.ui.components.LoadingPanel
import com.artemwhite.client.adapters.driving.ui.components.ObjectModelViewer
import com.artemwhite.client.adapters.driving.ui.components.StatusChip
import com.artemwhite.client.adapters.driving.ui.components.TerminalPanel
import com.artemwhite.client.adapters.driving.ui.detail.ObjectDetailViewModel
import com.artemwhite.client.adapters.driving.ui.theme.EvaBackgroundDark
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary

/** Округление до 1 знака без String.format (недоступен в common-коде). */
private fun Double.fmt1(): String {
    val v = kotlin.math.round(this * 10.0) / 10.0
    return v.toString()
}

@Composable
fun ObjectDetailScreen(
    objectId: String,
    container: AppDependencies,
    onBack: () -> Unit,
    onOpenLocalEarth: () -> Unit,
    onOpenFullscreenViewer: (String) -> Unit,
    onOpenMapAt: (String) -> Unit,
) {
    val viewModel: ObjectDetailViewModel = viewModel {
        ObjectDetailViewModel(
            catalogGateway = container.catalogGateway,
            satelliteGateway = container.satelliteGateway,
            favoritesGateway = container.favoritesGateway,
            imageGateway = container.imageGateway,
            session = container.session,
        )
    }
    LaunchedEffect(objectId) { viewModel.load(objectId) }

    val objectState by viewModel.objectState.collectAsState()
    val passesState by viewModel.passesState.collectAsState()
    val nasaState by viewModel.nasaState.collectAsState()
    val favoriteAction by viewModel.favoriteAction.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EvaBackgroundDark)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudButton("← Назад", onBack)
        }

        when (val obj = objectState) {
            is UiState.Loading -> LoadingPanel()
            is UiState.Error -> ErrorPanel(obj.message, onRetry = { viewModel.load(objectId, force = true) })
            is UiState.Empty -> EmptyPanel("Объект не найден")
            is UiState.Success -> {
                val o = obj.data
                // Земля открывается как локальная карта (§8): маршрут из избранного/поиска
                // попадает сюда, т.к. у Favorite нет sourceId — перенаправляем после загрузки.
                LaunchedEffect(o.id) { if (isEarth(o)) onOpenLocalEarth() }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    GlowText(o.name, style = MaterialTheme.typography.headlineMedium)
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusChip(o.category.displayLabel(o.subcategory), o.category.color())
                        StatusChip(o.status.label(), o.status.color())
                    }
                    if (o.description.isNotBlank()) {
                        Text(
                            text = o.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }

                    // Источник данных.
                    TerminalPanel(title = "ИСТОЧНИК", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Text(
                            text = "ID: ${o.id}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Источник: ${o.sourceType.name} (${o.sourceId})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Добавить в избранное.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HudButton("★ В избранное", onClick = { viewModel.addToFavorites(o.id) }, accent = EvaSecondary)
                        when (val f = favoriteAction) {
                            is SubmitState.Submitting -> Text("...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            is SubmitState.Done -> Text(f.message ?: "Готово", color = MaterialTheme.colorScheme.primary)
                            is SubmitState.Failed -> Text(f.message, color = EvaDanger)
                            SubmitState.Idle -> {}
                        }
                    }

                    // 3D-модель объекта (§7/§8): спутник/станция — процедурная модель, прочие — заглушка.
                    TerminalPanel(title = "3D-МОДЕЛЬ", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        ObjectModelViewer(
                            obj = o,
                            modifier = Modifier.fillMaxWidth().height(300.dp),
                            interactive = false,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HudButton(
                                text = "Подробнее",
                                onClick = {
                                    when (navigateToObject(OpenSource.OBJECT_PAGE, o)) {
                                        ObjectScreen.LOCAL_EARTH -> onOpenLocalEarth()
                                        else -> onOpenFullscreenViewer(o.id)
                                    }
                                },
                                accent = EvaSecondary,
                            )
                            if (canOpenOnMap(o)) {
                                HudButton(
                                    text = "Открыть на общей карте",
                                    onClick = { onOpenMapAt(o.id) },
                                    accent = EvaSecondary,
                                )
                            }
                        }
                    }

                    // Пролёты — только для спутников; прочие типы не имеют орбитальных данных.
                    if (o.category == ObjectCategory.SATELLITE) {
                        TerminalPanel(title = "БЛИЖАЙШИЕ ПРОЛЁТЫ", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            when (val passes = passesState) {
                                is UiState.Loading -> LoadingPanel()
                                is UiState.Error -> ErrorPanel(passes.message, onRetry = { viewModel.load(objectId, force = true) })
                                is UiState.Empty -> EmptyPanel("Нет данных о пролётах")
                                is UiState.Success -> {
                                    if (passes.data.isEmpty()) {
                                        EmptyPanel("Нет данных о пролётах")
                                    } else {
                                        passes.data.forEach { p ->
                                            Text(
                                                text = "${p.start} → ${p.end}  ·  макс. возвышение ${p.maxElevation.fmt1()}°",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        TerminalPanel(title = "ОРБИТАЛЬНЫЕ ДАННЫЕ", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Text(
                                text = "ОРБИТАЛЬНЫЕ ДАННЫЕ НЕ ПРИМЕНИМЫ",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                    }

                    // NASA. Изображение опционально: сбой не ломает карточку.
                    when (val nasa = nasaState) {
                        is UiState.Success -> {
                            var imageFailed by remember { mutableStateOf(false) }
                            TerminalPanel(
                                title = "NASA · ${nasa.data.title.ifBlank { "Изображение" }}",
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            ) {
                                if (imageFailed) {
                                    Text(
                                        text = "Изображение недоступно",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    AsyncImage(
                                        model = nasa.data.imageUrl,
                                        contentDescription = nasa.data.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(200.dp),
                                        onLoading = { imageFailed = false },
                                        onSuccess = { imageFailed = false },
                                        onError = { imageFailed = true },
                                    )
                                }
                                if (nasa.data.description.isNotBlank()) {
                                    Text(
                                        text = nasa.data.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                        else -> {}
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
