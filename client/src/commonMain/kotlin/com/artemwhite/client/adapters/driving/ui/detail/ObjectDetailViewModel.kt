package com.artemwhite.client.adapters.driving.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.port.CatalogGateway
import com.artemwhite.client.core.application.port.FavoritesGateway
import com.artemwhite.client.core.application.port.ImageGateway
import com.artemwhite.client.core.application.port.SatelliteGateway
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.application.toUiState
import com.artemwhite.client.core.domain.model.NasaImage
import com.artemwhite.client.core.domain.model.PassPrediction
import com.artemwhite.client.core.domain.model.Position
import com.artemwhite.client.core.domain.model.SpaceObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ObjectDetailViewModel(
    private val catalogGateway: CatalogGateway,
    private val satelliteGateway: SatelliteGateway,
    private val favoritesGateway: FavoritesGateway,
    private val imageGateway: ImageGateway,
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
            val result = catalogGateway.get(id)
            _object.value = result.toUiState()
            (result as? ApiResult.Success)?.let { loadNasa(it.data.name) }
        }
        viewModelScope.launch {
            _position.value = UiState.Loading
            _position.value = satelliteGateway.position(id).toUiState()
        }
        viewModelScope.launch {
            _passes.value = UiState.Loading
            _passes.value = satelliteGateway.passes(id).toUiState()
        }
    }

    private fun loadNasa(name: String) {
        viewModelScope.launch {
            val image = imageGateway.searchImage(name)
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
            _favoriteAction.value = when (val r = favoritesGateway.add(userId, objectId)) {
                is ApiResult.Success -> SubmitState.Done("Добавлено в избранное")
                is ApiResult.Failure -> SubmitState.Failed(r.message)
            }
        }
    }
}
