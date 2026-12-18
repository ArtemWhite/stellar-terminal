package com.artemwhite.client.data

import com.artemwhite.client.core.ProblemDetail
import com.artemwhite.client.data.model.User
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RepositoriesTest {

    @Test
    fun sessionManagerRestoresTokenOnInit() {
        val session = SessionManager(FakeTokenStorage("tok"))
        assertEquals("tok", session.token)
        assertTrue(session.isLoggedIn)
    }

    @Test
    fun onLoggedInSetsStateAndPersistsToken() {
        val storage = FakeTokenStorage()
        val session = SessionManager(storage)
        val auth = sampleAuthResponse(token = "new-tok")

        session.onLoggedIn(auth)

        assertEquals("new-tok", session.token)
        assertEquals(auth.user, session.currentUser)
        assertTrue(session.isLoggedIn)
        assertEquals("new-tok", storage.load())
        assertEquals(1, storage.saveCalls)
    }

    @Test
    fun logoutClearsStateAndStorage() {
        val storage = FakeTokenStorage("tok")
        val session = SessionManager(storage)

        session.logout()

        assertNull(session.token)
        assertNull(session.currentUser)
        assertFalse(session.isLoggedIn)
        assertNull(storage.load())
        assertEquals(1, storage.clearCalls)
    }

    @Test
    fun stateFlowReflectsMutations() = runTest {
        val session = SessionManager(FakeTokenStorage())
        assertEquals(SessionState(null, null), session.state.value)

        val auth = sampleAuthResponse(token = "t")
        session.onLoggedIn(auth)
        assertEquals(SessionState("t", auth.user), session.state.value)

        session.logout()
        assertEquals(SessionState(null, null), session.state.value)
    }

    @Test
    fun loginSuccessSetsSession() = runTest {
        val auth = sampleAuthResponse(token = "tok", user = sampleUser())
        val engine = MockEngine { respondJson(testJson.encodeToString(auth)) }
        val session = SessionManager(FakeTokenStorage())
        val repository = AuthRepository(ApiClient(engine), session)

        val result = repository.login("neo@example.com", "secret")

        assertEquals(auth.user, assertIs<ApiResult.Success<User>>(result).data)
        assertTrue(session.isLoggedIn)
        assertEquals("tok", session.token)
        assertEquals(auth.user, session.currentUser)
    }

    @Test
    fun registerMapsFailureAndLeavesSessionSignedOut() = runTest {
        val detail = ProblemDetail(detail = "Никнейм уже занят", status = 409)
        val engine = MockEngine { respondJson(testJson.encodeToString(detail), HttpStatusCode.Conflict) }
        val session = SessionManager(FakeTokenStorage())
        val repository = AuthRepository(ApiClient(engine), session)

        val result = repository.register("neo", "neo@example.com", "secret")

        val failure = assertIs<ApiResult.Failure>(result)
        assertEquals("Никнейм уже занят", failure.message)
        assertEquals(409, failure.statusCode)
        assertFalse(session.isLoggedIn)
    }
}
