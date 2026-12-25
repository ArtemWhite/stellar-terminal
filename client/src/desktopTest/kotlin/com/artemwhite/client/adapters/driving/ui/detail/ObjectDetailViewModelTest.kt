package com.artemwhite.client.adapters.driving.ui.detail

import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.adapters.driven.catalog.CatalogHttpAdapter
import com.artemwhite.client.adapters.driven.catalog.toDto
import com.artemwhite.client.adapters.driven.user.UserHttpAdapter
import com.artemwhite.client.adapters.driven.nasa.NasaClient
import com.artemwhite.client.adapters.driven.nasa.NasaCollection
import com.artemwhite.client.adapters.driven.nasa.NasaCollectionBody
import com.artemwhite.client.core.domain.model.NasaImage
import com.artemwhite.client.adapters.driven.nasa.NasaItem
import com.artemwhite.client.adapters.driven.nasa.NasaItemData
import com.artemwhite.client.adapters.driven.nasa.NasaLink
import com.artemwhite.client.adapters.driven.satellite.SatelliteHttpAdapter
import com.artemwhite.client.adapters.driven.satellite.toDto
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.respondJson
import com.artemwhite.client.testutil.samplePassPrediction
import com.artemwhite.client.testutil.samplePosition
import com.artemwhite.client.testutil.sampleSpaceObject
import com.artemwhite.client.testutil.testJson
import com.artemwhite.client.testutil.testMockEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.encodeToString
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class ObjectDetailViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun nasaClientWithImage(): NasaClient {
        val body = testJson.encodeToString(
            NasaCollection(
                collection = NasaCollectionBody(
                    items = listOf(
                        NasaItem(
                            data = listOf(NasaItemData(title = "ISS", description = "station", nasa_id = "iss", media_type = "image")),
                            links = listOf(NasaLink(href = "https://e.com/iss~thumb.jpg", rel = "preview", render = "image")),
                        ),
                    ),
                ),
            ),
        )
        return NasaClient(testMockEngine(mainDispatcher) { respondJson(body) }, null)
    }

    @Test
    fun loadPopulatesObjectPositionPassesAndNasa() = runTest(mainDispatcher) {
        val obj = sampleSpaceObject(id = "1", name = "ISS")
        val apiEngine = testMockEngine(mainDispatcher) { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/position") -> respondJson(testJson.encodeToString(samplePosition().toDto()))
                path.endsWith("/passes") -> respondJson(testJson.encodeToString(listOf(samplePassPrediction().toDto())))
                else -> respondJson(testJson.encodeToString(obj.toDto()))
            }
        }
        val api = ApiClient(apiEngine)
        val session = SessionManager(FakeTokenStorage())
        val viewModel = ObjectDetailViewModel(
            catalogGateway = CatalogHttpAdapter(api, "http://localhost:8081"),
            satelliteGateway = SatelliteHttpAdapter(api, "http://localhost:8085"),
            favoritesGateway = UserHttpAdapter(api, session, "http://localhost:8083"),
            imageGateway = nasaClientWithImage(),
            session = session,
        )

        viewModel.load("1")
        advanceUntilIdle()

        assertEquals(UiState.Success(obj), viewModel.objectState.value)
        assertEquals(UiState.Success(samplePosition()), viewModel.positionState.value)
        assertEquals(UiState.Success(listOf(samplePassPrediction())), viewModel.passesState.value)
        assertEquals("https://e.com/iss~thumb.jpg", assertIs<UiState.Success<NasaImage>>(viewModel.nasaState.value).data.imageUrl)
    }

    @Test
    fun addToFavoritesWithoutLoginFails() = runTest(mainDispatcher) {
        val session = SessionManager(FakeTokenStorage())
        val api = ApiClient(testMockEngine(mainDispatcher) { error("network should not be called when signed out") })
        val viewModel = ObjectDetailViewModel(
            catalogGateway = CatalogHttpAdapter(api, "http://localhost:8081"),
            satelliteGateway = SatelliteHttpAdapter(api, "http://localhost:8085"),
            favoritesGateway = UserHttpAdapter(api, session, "http://localhost:8083"),
            imageGateway = NasaClient(testMockEngine(mainDispatcher) { error("network should not be called when signed out") }, null),
            session = session,
        )

        viewModel.addToFavorites("1")
        advanceUntilIdle()

        val failed = assertIs<SubmitState.Failed>(viewModel.favoriteAction.value)
        assertEquals("Войдите, чтобы добавлять в избранное", failed.message)
    }
}
