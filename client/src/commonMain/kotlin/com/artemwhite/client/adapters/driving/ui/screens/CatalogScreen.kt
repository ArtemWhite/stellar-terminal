package com.artemwhite.client.adapters.driving.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.artemwhite.client.core.application.UiState
import kotlinx.coroutines.flow.distinctUntilChanged
import com.artemwhite.client.core.domain.model.ObjectCategory
import com.artemwhite.client.core.domain.model.ObjectStatus
import com.artemwhite.client.core.domain.navigation.OpenSource
import com.artemwhite.client.core.domain.navigation.ObjectScreen
import com.artemwhite.client.core.domain.navigation.navigateToObject
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.adapters.driving.ui.catalog.CatalogViewModel
import com.artemwhite.client.adapters.driving.ui.common.color
import com.artemwhite.client.adapters.driving.ui.common.glyph
import com.artemwhite.client.adapters.driving.ui.common.label
import com.artemwhite.client.core.domain.catalog.CatalogSortField
import com.artemwhite.client.core.domain.catalog.SortDirection
import com.artemwhite.client.core.domain.catalog.sortObjects
import com.artemwhite.client.core.domain.satellite.SpaceObjectType
import com.artemwhite.client.core.domain.satellite.spaceObjectType
import com.artemwhite.client.adapters.driving.ui.components.BootSequence
import com.artemwhite.client.adapters.driving.ui.components.ChromaticLogo
import com.artemwhite.client.adapters.driving.ui.components.DecodeText
import com.artemwhite.client.adapters.driving.ui.components.DossierCard
import com.artemwhite.client.adapters.driving.ui.components.EmptyPanel
import com.artemwhite.client.adapters.driving.ui.components.ErrorPanel
import com.artemwhite.client.adapters.driving.ui.components.HudButton
import com.artemwhite.client.adapters.driving.ui.components.LoadingPanel
import com.artemwhite.client.adapters.driving.ui.components.MatrixBackdrop
import com.artemwhite.client.adapters.driving.ui.components.SelectChip
import com.artemwhite.client.adapters.driving.ui.components.StatusChip
import com.artemwhite.client.adapters.driving.ui.theme.EvaDanger
import com.artemwhite.client.adapters.driving.ui.theme.EvaPrimary
import com.artemwhite.client.adapters.driving.ui.theme.EvaSecondary
import com.artemwhite.client.adapters.driving.ui.theme.EvaText
import com.artemwhite.client.adapters.driving.ui.theme.EvaViolet
import com.artemwhite.client.adapters.driving.ui.theme.GitSCyan
import com.artemwhite.client.adapters.driving.ui.theme.GitSGreen
import com.artemwhite.client.adapters.driving.ui.theme.GitSTextDim
import com.artemwhite.client.adapters.driving.ui.theme.GitSViolet

/** Стартовый экран «ORBITWATCH»: список объектов в стиле Ghost in the Shell. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    container: AppDependencies,
    onOpenDetail: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenLocalEarth: () -> Unit,
) {
    val viewModel: CatalogViewModel = viewModel { CatalogViewModel(container.catalogGateway) }
    val state by viewModel.state.collectAsState()
    val session by container.session.state.collectAsState()
    val settings by container.settingsController.settings.collectAsState()

    var booted by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        MatrixBackdrop(effects = settings.backgroundEffects, modifier = Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize()) {
            // Шапка: логотип с хроматической аберрацией + навигация.
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    ChromaticLogo("ORBITWATCH")
                    Text(
                        text = "軌道監視 · ORBITAL SURVEILLANCE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                        color = GitSViolet,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HudButton("Карта", onOpenMap, accent = EvaViolet)
                    Spacer(Modifier.width(8.dp))
                    HudButton("Избранное", onOpenFavorites, accent = EvaSecondary)
                    Spacer(Modifier.width(8.dp))
                    if (session.isLoggedIn) {
                        StatusChip(session.user?.nickname ?: "В системе", MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        HudButton("Выйти", onClick = { container.session.logout() }, accent = EvaDanger)
                    } else {
                        HudButton("Войти", onOpenLogin, accent = EvaPrimary)
                    }
                }
            }

            // Поиск.
            OutlinedTextField(
                value = state.filters.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                label = { Text("ПОИСК ПО НАЗВАНИЮ") },
                singleLine = true,
                shape = RectangleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GitSGreen,
                    unfocusedBorderColor = GitSCyan.copy(alpha = 0.35f),
                    focusedLabelColor = GitSGreen,
                    unfocusedLabelColor = GitSTextDim,
                    cursorColor = GitSGreen,
                    focusedTextColor = EvaText,
                    unfocusedTextColor = EvaText,
                ),
            )

            // Фильтры (сгруппированы — закон Хика).
            FilterSection("КАТЕГОРИЯ") {
                SelectChip("Все", state.filters.category == null, GitSCyan) { viewModel.setCategory(null) }
                ObjectCategory.entries.forEach { c ->
                    SelectChip(c.label(), state.filters.category == c, GitSCyan) { viewModel.setCategory(c) }
                }
            }
            FilterSection("СТАТУС") {
                SelectChip("Любой", state.filters.status == null, GitSCyan) { viewModel.setStatus(null) }
                ObjectStatus.entries.forEach { s ->
                    SelectChip(s.label(), state.filters.status == s, GitSCyan) { viewModel.setStatus(s) }
                }
            }

            // Клиентская сортировка: не трогает фильтры/бэкенд, только переупорядочивает
            // уже загруженный список (состояние хранится в MapSettings).
            FilterSection("СОРТИРОВКА") {
                CatalogSortField.entries.forEach { f ->
                    SelectChip(
                        label = f.label(),
                        selected = settings.catalogSortField == f,
                        color = GitSCyan,
                    ) {
                        container.settingsController.update(settings.copy(catalogSortField = f))
                    }
                }
                HudButton(
                    text = if (settings.catalogSortAscending) "▲" else "▼",
                    onClick = {
                        container.settingsController.update(
                            settings.copy(catalogSortAscending = !settings.catalogSortAscending),
                        )
                    },
                    accent = GitSCyan,
                )
            }

            if (state.total > 0) {
                DecodeText(
                    text = "НАЙДЕНО: ${state.total}",
                    color = GitSGreen,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    key = state.total,
                    staggerMs = 30,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            when (val ui = state.objects) {
                is UiState.Loading -> LoadingPanel()
                is UiState.Error -> ErrorPanel(ui.message, onRetry = viewModel::refresh)
                is UiState.Empty -> EmptyPanel("Ничего не найдено по заданным фильтрам")
                is UiState.Success -> {
                    // Клиентская сортировка отображаемого списка (чистая функция из core).
                    val sortField = settings.catalogSortField
                    val sortAscending = settings.catalogSortAscending
                    val sorted = remember(ui.data, sortField, sortAscending) {
                        sortObjects(
                            ui.data,
                            sortField,
                            if (sortAscending) SortDirection.ASC else SortDirection.DESC,
                        )
                    }
                    val listState = rememberLazyListState()

                    // Информационные группирующие чипы визуальных типов спутников (цвет +
                    // счётчик). Показываются только при выбранной категории «Спутник»;
                    // фильтр не меняют (display-only).
                    if (state.filters.category == ObjectCategory.SATELLITE) {
                        FilterSection("ТИП СПУТНИКА") {
                            SpaceObjectType.entries.forEach { type ->
                                val count = sorted.count { it.spaceObjectType() == type }
                                SelectChip(
                                    label = "${type.glyph()} ${type.label()} $count",
                                    selected = true,
                                    color = type.color(),
                                ) { /* display-only: клик не меняет фильтр */ }
                            }
                        }
                    }

                    // Дозагрузка следующей страницы при прокрутке к концу (best practice для ленивых списков).
                    LaunchedEffect(listState, ui.data.size, state.hasMore) {
                        snapshotFlow {
                            val info = listState.layoutInfo
                            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                            last >= info.totalItemsCount - 4
                        }
                            .distinctUntilChanged()
                            .collect { nearEnd -> if (nearEnd) viewModel.loadMore() }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(sorted, key = { _, it -> it.id }) { index, obj ->
                            DossierCard(
                                obj = obj,
                                index = index,
                                hero = index == 0,
                                onClick = {
                                    // §8: из каталога Земля открывает локальную карту, остальное — страницу объекта.
                                    when (navigateToObject(OpenSource.CATALOG, obj)) {
                                        ObjectScreen.LOCAL_EARTH -> onOpenLocalEarth()
                                        else -> onOpenDetail(obj.id)
                                    }
                                },
                            )
                        }
                        if (state.hasMore) {
                            item(key = "load-more") {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (state.loadingMore) "ЗАГРУЗКА…" else "ПРОКРУТИТЕ ДЛЯ ЗАГРУЗКИ",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                        color = GitSTextDim,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OrbitWatchStatusLine(total = state.total)
        }

        if (!booted) {
            BootSequence(onDone = { booted = true }, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Русская подпись поля сортировки каталога. */
private fun CatalogSortField.label(): String = when (this) {
    CatalogSortField.NAME -> "Имя"
    CatalogSortField.TYPE -> "Тип"
    CatalogSortField.STATUS -> "Статус"
    CatalogSortField.UPDATED -> "Дата обновления"
}

/** Секция фильтра с заголовком-группой (закон Хика). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        DecodeText(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            color = GitSTextDim,
            staggerMs = 25,
        )
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

/** Нижняя строка состояния: живой индикатор, число узлов и «END OF STREAM». */
@Composable
private fun OrbitWatchStatusLine(total: Long) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(GitSGreen, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = GitSGreen,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "NODES: $total",
            style = MaterialTheme.typography.labelSmall,
            color = GitSTextDim,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "SYNC 88.4% · LOCK",
            style = MaterialTheme.typography.labelSmall,
            color = GitSTextDim,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "END OF STREAM ▮",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
            color = GitSCyan,
        )
    }
}
