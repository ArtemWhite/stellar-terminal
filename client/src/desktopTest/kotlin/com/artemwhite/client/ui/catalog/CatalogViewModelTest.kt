package com.artemwhite.client.ui.catalog

import com.artemwhite.client.core.UiState
import com.artemwhite.client.data.ApiClient
import com.artemwhite.client.data.CatalogRepository
import com.artemwhite.client.data.model.Page
import com.artemwhite.client.data.model.SpaceObject
import com.artemwhite.client.testutil.respondJson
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
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun pageJson(items: List<SpaceObject>, total: Long = items.size.toLong()): String =
        testJson.encodeToString(Page(items = items, page = 0, size = 200, total = total))

    @Test
    fun searchSuccessPopulatesObjectsAndTotal() = runTest(mainDispatcher) {
        val items = listOf(sampleSpaceObject(id = "1"), sampleSpaceObject(id = "2", name = "Hubble"))
        val engine = testMockEngine(mainDispatcher) { respondJson(pageJson(items)) }
        val viewModel = CatalogViewModel(CatalogRepository(ApiClient(engine)))

        advanceUntilIdle()

        assertEquals(UiState.Success(items), viewModel.state.value.objects)
        assertEquals(2L, viewModel.state.value.total)
    }

    @Test
    fun emptySearchMapsToEmptyState() = runTest(mainDispatcher) {
        val engine = testMockEngine(mainDispatcher) { respondJson(pageJson(emptyList(), total = 0)) }
        val viewModel = CatalogViewModel(CatalogRepository(ApiClient(engine)))

        advanceUntilIdle()

        assertEquals(UiState.Empty, viewModel.state.value.objects)
    }

    @Test
    fun searchErrorMapsToErrorState() = runTest(mainDispatcher) {
        val engine = testMockEngine(mainDispatcher) { throw IOException("boom") }
        val viewModel = CatalogViewModel(CatalogRepository(ApiClient(engine)))

        advanceUntilIdle()

        val error = assertIs<UiState.Error>(viewModel.state.value.objects)
        assertEquals("Нет соединения с сервером. Проверьте, что backend запущен", error.message)
    }
}
