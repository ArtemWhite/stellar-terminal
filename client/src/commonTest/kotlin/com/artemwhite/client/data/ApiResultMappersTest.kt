package com.artemwhite.client.data

import com.artemwhite.client.core.UiState
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiResultMappersTest {

    @Test
    fun successMapsToUiSuccess() {
        assertEquals(UiState.Success("payload"), ApiResult.Success("payload").toUiState())
    }

    @Test
    fun failureMapsToUiError() {
        assertEquals(UiState.Error("oops"), ApiResult.Failure("oops", 500).toUiState())
    }
}
