package com.artemwhite.client.adapters.driving.ui.auth

import com.artemwhite.client.adapters.driven.http.ProblemDetail
import com.artemwhite.client.core.application.SubmitState
import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.adapters.driven.user.UserHttpAdapter
import com.artemwhite.client.adapters.driven.user.toDto
import com.artemwhite.client.core.application.usecase.AuthenticateUseCase
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.respondJson
import com.artemwhite.client.testutil.sampleAuthResponse
import com.artemwhite.client.testutil.testJson
import com.artemwhite.client.testutil.testMockEngine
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loginSuccessUpdatesSessionAndSubmitState() = runTest(mainDispatcher) {
        val auth = sampleAuthResponse(token = "tok")
        val engine = testMockEngine(mainDispatcher) { respondJson(testJson.encodeToString(auth.toDto())) }
        val session = SessionManager(FakeTokenStorage())
        val viewModel = AuthViewModel(AuthenticateUseCase(UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083"), session))

        viewModel.login("neo@example.com", "secret")
        advanceUntilIdle()

        assertEquals(SubmitState.Done(), viewModel.submitState.value)
        assertTrue(session.isLoggedIn)
        assertEquals("tok", session.token)
    }

    @Test
    fun loginFailureSurfacesServerMessage() = runTest(mainDispatcher) {
        val detail = ProblemDetail(detail = "Неверный логин или пароль", status = 401)
        val engine = testMockEngine(mainDispatcher) { respondJson(testJson.encodeToString(detail), HttpStatusCode.Unauthorized) }
        val session = SessionManager(FakeTokenStorage())
        val viewModel = AuthViewModel(AuthenticateUseCase(UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083"), session))

        viewModel.login("neo@example.com", "wrong")
        advanceUntilIdle()

        val failed = assertIs<SubmitState.Failed>(viewModel.submitState.value)
        assertEquals("Неверный логин или пароль", failed.message)
    }
}
