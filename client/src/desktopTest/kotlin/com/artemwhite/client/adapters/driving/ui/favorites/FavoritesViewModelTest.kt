package com.artemwhite.client.adapters.driving.ui.favorites

import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.core.application.UiState
import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.adapters.driven.user.UserHttpAdapter
import com.artemwhite.client.adapters.driven.user.FavoritePageDto
import com.artemwhite.client.adapters.driven.user.toDto
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.domain.model.Favorite
import com.artemwhite.client.core.domain.model.Page
import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.respondJson
import com.artemwhite.client.testutil.sampleAuthResponse
import com.artemwhite.client.testutil.sampleFavorite
import com.artemwhite.client.testutil.testJson
import com.artemwhite.client.testutil.testMockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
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
class FavoritesViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun favoritesPageJson(favorites: List<Favorite>): String =
        testJson.encodeToString(FavoritePageDto(items = favorites.map { it.toDto() }, page = 0, size = 200, total = favorites.size.toLong()))

    @Test
    fun listWithoutLoginShowsLoginError() = runTest(mainDispatcher) {
        val session = SessionManager(FakeTokenStorage())
        val engine = testMockEngine(mainDispatcher) { error("network should not be called when signed out") }
        val viewModel = FavoritesViewModel(UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083"), session)

        advanceUntilIdle()

        val error = assertIs<UiState.Error>(viewModel.state.value)
        assertEquals("Войдите в аккаунт, чтобы видеть избранное", error.message)
    }

    @Test
    fun removeSuccessTriggersRefresh() = runTest(mainDispatcher) {
        val session = SessionManager(FakeTokenStorage())
        session.onLoggedIn(sampleAuthResponse(token = "tok"))

        var listCalls = 0
        var deleteCalls = 0
        val engine = testMockEngine(mainDispatcher) { request ->
            when (request.method) {
                HttpMethod.Delete -> {
                    deleteCalls++
                    respond("", HttpStatusCode.NoContent)
                }
                else -> {
                    listCalls++
                    respondJson(favoritesPageJson(listOf(sampleFavorite())))
                }
            }
        }
        val viewModel = FavoritesViewModel(UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083"), session)
        advanceUntilIdle()

        assertEquals(1, listCalls)
        assertEquals(UiState.Success(listOf(sampleFavorite())), viewModel.state.value)

        viewModel.remove("1")
        advanceUntilIdle()

        assertEquals(1, deleteCalls)
        assertEquals(2, listCalls)
        assertEquals(SubmitState.Idle, viewModel.removeAction.value)
        assertEquals(UiState.Success(listOf(sampleFavorite())), viewModel.state.value)
    }
}
