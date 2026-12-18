package com.artemwhite.client.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.UiState
import com.artemwhite.client.data.ApiResult
import com.artemwhite.client.data.CatalogRepository
import com.artemwhite.client.data.model.SpaceObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Загружает весь каталог для карты космоса **постепенно**: страница за страницей,
 * не блокируя UI. Карта наполняется плавно по мере подгрузки порций, а не одним
 * гигантским запросом.
 */
class MapViewModel(private val repository: CatalogRepository) : ViewModel() {
    private val _objects = MutableStateFlow<UiState<List<SpaceObject>>>(UiState.Loading)
    val objects: StateFlow<UiState<List<SpaceObject>>> = _objects.asStateFlow()

    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _objects.value = UiState.Loading
            val all = mutableListOf<SpaceObject>()
            var page = 0
            var total = Long.MAX_VALUE
            var firstError: String? = null

            while (page * PAGE_SIZE < total) {
                when (val r = repository.search(null, null, null, page = page, size = PAGE_SIZE)) {
                    is ApiResult.Success -> {
                        total = r.data.total
                        all += r.data.items
                        _objects.value =
                            if (all.isEmpty()) UiState.Empty else UiState.Success(all.toList())
                        if (r.data.items.isEmpty()) break
                    }
                    is ApiResult.Failure -> {
                        if (firstError == null) firstError = r.message
                        break
                    }
                }
                page++
                yield() // отдаём управление UI между порциями, чтобы не было «замираний»
            }

            if (all.isEmpty() && firstError != null) {
                _objects.value = UiState.Error(firstError!!)
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 100
    }
}
