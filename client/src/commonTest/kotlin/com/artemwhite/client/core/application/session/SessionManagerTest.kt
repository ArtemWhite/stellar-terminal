package com.artemwhite.client.core.application.session

import com.artemwhite.client.testutil.FakeTokenStorage
import com.artemwhite.client.testutil.sampleAuthResponse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagerTest {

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
}
