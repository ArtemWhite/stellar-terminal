package com.artemwhite.client.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.UiState
import com.artemwhite.client.data.ApiResult
import com.artemwhite.client.data.CatalogRepository
import com.artemwhite.client.data.model.ObjectCategory
import com.artemwhite.client.data.model.ObjectStatus
import com.artemwhite.client.data.model.SpaceObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/** Фильтры каталога. */
data class CatalogFilters(
    val category: ObjectCategory? = null,
    val status: ObjectStatus? = null,
    val query: String = "",
)

/** Состояние экрана каталога: список объектов + активные фильтры. */
data class CatalogUiState(
    val objects: UiState<List<SpaceObject>> = UiState.Loading,
    val filters: CatalogFilters = CatalogFilters(),
    val total: Long = 0,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
)

class CatalogViewModel(private val repository: CatalogRepository) : ViewModel() {
    private val _state = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var nextPage = 0

    init {
        refresh()
    }

    fun setCategory(category: ObjectCategory?) {
        val f = _state.value.filters.copy(category = category)
        _state.value = _state.value.copy(filters = f)
        refresh()
    }

    fun setStatus(status: ObjectStatus?) {
        val f = _state.value.filters.copy(status = status)
        _state.value = _state.value.copy(filters = f)
        refresh()
    }

    fun setQuery(query: String) {
        val f = _state.value.filters.copy(query = query)
        _state.value = _state.value.copy(filters = f)
        refresh()
    }

    /** Перезагружает каталог с первой страницы (смена фильтров/поиска). */
    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(
                objects = UiState.Loading,
                total = 0,
                hasMore = false,
                loadingMore = false,
            )
            nextPage = 0
            loadBatch(reset = true)
        }
    }

    /** Дозагружает следующую порцию (вызывается при прокрутке к концу списка). */
    fun loadMore() {
        val s = _state.value
        if (s.loadingMore || !s.hasMore) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(loadingMore = true)
            loadBatch(reset = false)
        }
    }

    /**
     * Грузит одну «порцию» — до [PAGES_PER_BATCH] страниц подряд (обычно 500 объектов),
     * чтобы список наполнялся крупными кусками и не подтормаживал. Бэкенд отдаёт не
     * больше [PAGE_SIZE] объектов за запрос, поэтому порция собирается из нескольких запросов.
     */
    private suspend fun loadBatch(reset: Boolean) {
        val s = _state.value
        val query = s.filters.query.trim().takeIf { it.isNotEmpty() }
        val current = if (reset) emptyList() else (s.objects as? UiState.Success)?.data ?: emptyList()
        var all = current
        var total = s.total
        var failure: String? = null
        var reachedEnd = false

        for (i in 0 until PAGES_PER_BATCH) {
            when (val r = repository.search(s.filters.category, s.filters.status, query, page = nextPage, size = PAGE_SIZE)) {
                is ApiResult.Success -> {
                    all = all + r.data.items
                    total = r.data.total
                    nextPage++
                    if (r.data.items.isEmpty() || all.size >= r.data.total) {
                        reachedEnd = true
                        break
                    }
                }
                is ApiResult.Failure -> {
                    failure = r.message
                    break
                }
            }
            yield()
        }

        val hasMore = !reachedEnd && failure == null && all.size < total
        _state.value = _state.value.copy(
            objects = when {
                failure != null && all.isEmpty() -> UiState.Error(failure)
                all.isEmpty() -> UiState.Empty
                else -> UiState.Success(all)
            },
            total = total,
            hasMore = hasMore,
            loadingMore = false,
        )
    }

    private companion object {
        const val PAGE_SIZE = 100 // соответствует MAX_PAGE_SIZE на бэкенде
        const val PAGES_PER_BATCH = 5 // 500 объектов за одну дозагрузку
    }
}
