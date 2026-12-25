package com.artemwhite.client.core.application
import com.artemwhite.client.core.application.ApiResult
import com.artemwhite.client.core.application.toUiState

import com.artemwhite.client.core.application.UiState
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
