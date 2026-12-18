package com.artemwhite.client.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.SubmitState
import com.artemwhite.client.core.UiState
import com.artemwhite.client.data.ApiResult
import com.artemwhite.client.data.CatalogRepository
import com.artemwhite.client.data.FavoritesRepository
import com.artemwhite.client.data.NasaClient
import com.artemwhite.client.data.NasaImage
import com.artemwhite.client.data.SatelliteRepository
import com.artemwhite.client.data.SessionManager
import com.artemwhite.client.data.model.PassPrediction
import com.artemwhite.client.data.model.Position
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.data.toUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ObjectDetailViewModel(
    private val catalogRepository: CatalogRepository,
    private val satelliteRepository: SatelliteRepository,
    private val favoritesRepository: FavoritesRepository,
    private val nasaClient: NasaClient,
    private val session: SessionManager,
) : ViewModel() {
    private val _object = MutableStateFlow<UiState<SpaceObject>>(UiState.Loading)
    val objectState: StateFlow<UiState<SpaceObject>> = _object.asStateFlow()

    private val _position = MutableStateFlow<UiState<Position>>(UiState.Loading)
    val positionState: StateFlow<UiState<Position>> = _position.asStateFlow()

    private val _passes = MutableStateFlow<UiState<List<PassPrediction>>>(UiState.Loading)
    val passesState: StateFlow<UiState<List<PassPrediction>>> = _passes.asStateFlow()

    private val _nasa = MutableStateFlow<UiState<NasaImage>>(UiState.Empty)
    val nasaState: StateFlow<UiState<NasaImage>> = _nasa.asStateFlow()

    private val _favoriteAction = MutableStateFlow<SubmitState>(SubmitState.Idle)
    val favoriteAction: StateFlow<SubmitState> = _favoriteAction.asStateFlow()

    private var loadedId: String? = null

    fun load(id: String) {
        if (loadedId == id) return
        loadedId = id

        viewModelScope.launch {
            _object.value = UiState.Loading
            val result = catalogRepository.get(id)
            _object.value = result.toUiState()
            (result as? ApiResult.Success)?.let { loadNasa(it.data.name) }
        }
        viewModelScope.launch {
            _position.value = UiState.Loading
            _position.value = satelliteRepository.position(id).toUiState()
        }
        viewModelScope.launch {
            _passes.value = UiState.Loading
            _passes.value = satelliteRepository.passes(id).toUiState()
        }
    }

    private fun loadNasa(name: String) {
        viewModelScope.launch {
            val image = nasaClient.searchImage(name)
            _nasa.value = if (image != null) UiState.Success(image) else UiState.Empty
        }
    }

    fun addToFavorites(objectId: String) {
        val userId = session.currentUser?.id
        if (userId == null) {
            _favoriteAction.value = SubmitState.Failed("Войдите, чтобы добавлять в избранное")
            return
        }
        if (_favoriteAction.value is SubmitState.Submitting) return
        _favoriteAction.value = SubmitState.Submitting
        viewModelScope.launch {
            _favoriteAction.value = when (val r = favoritesRepository.add(userId, objectId)) {
                is ApiResult.Success -> SubmitState.Done("Добавлено в избранное")
                is ApiResult.Failure -> SubmitState.Failed(r.message)
            }
        }
    }
}
