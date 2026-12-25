package com.artemwhite.client.core.application.usecase

import com.artemwhite.client.adapters.driven.http.ApiClient
import com.artemwhite.client.adapters.driven.http.ProblemDetail
import com.artemwhite.client.adapters.driven.user.UserHttpAdapter
import com.artemwhite.client.adapters.driven.user.toDto
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.session.SessionManager
import com.artemwhite.client.core.domain.model.User
import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.respondJson
import com.artemwhite.client.testutil.sampleAuthResponse
import com.artemwhite.client.testutil.sampleUser
import com.artemwhite.client.testutil.testJson
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AuthenticateUseCaseTest {

    @Test
    fun loginSuccessSetsSession() = runTest {
        val auth = sampleAuthResponse(token = "tok", user = sampleUser())
        val engine = MockEngine { respondJson(testJson.encodeToString(auth.toDto())) }
        val session = SessionManager(FakeTokenStorage())
        val useCase = AuthenticateUseCase(UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083"), session)

        val result = useCase.login("neo@example.com", "secret")

        assertEquals(auth.user, assertIs<ApiResult.Success<User>>(result).data)
        assertTrue(session.isLoggedIn)
        assertEquals("tok", session.token)
        assertEquals(auth.user, session.currentUser)
    }

    @Test
    fun registerFailureLeavesSessionSignedOut() = runTest {
        val detail = ProblemDetail(detail = "Никнейм уже занят", status = 409)
        val engine = MockEngine { respondJson(testJson.encodeToString(detail), HttpStatusCode.Conflict) }
        val session = SessionManager(FakeTokenStorage())
        val useCase = AuthenticateUseCase(UserHttpAdapter(ApiClient(engine), session, "http://localhost:8083"), session)

        val result = useCase.register("neo", "neo@example.com", "secret")

        val failure = assertIs<ApiResult.Failure>(result)
        assertEquals("Никнейм уже занят", failure.message)
        assertEquals(409, failure.statusCode)
        assertFalse(session.isLoggedIn)
    }
}
