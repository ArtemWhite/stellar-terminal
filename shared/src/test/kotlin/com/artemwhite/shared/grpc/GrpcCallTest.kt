package com.artemwhite.shared.grpc

import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GrpcCallTest {
    @Test
    fun `retries transient failures and eventually succeeds`() {
        val attempts = AtomicInteger(0)
        val result =
            GrpcCall.withRetry(maxAttempts = 3, initialBackoffMs = 1L) {
                if (attempts.incrementAndGet() < 3) throw Status.UNAVAILABLE.asRuntimeException()
                "ok"
            }
        assertEquals("ok", result)
        assertEquals(3, attempts.get())
    }

    @Test
    fun `does not retry a non-retryable status`() {
        val attempts = AtomicInteger(0)
        assertFailsWith<StatusRuntimeException> {
            GrpcCall.withRetry(maxAttempts = 3, initialBackoffMs = 1L) {
                attempts.incrementAndGet()
                throw Status.NOT_FOUND.asRuntimeException()
            }
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `gives up after the maximum number of attempts`() {
        val attempts = AtomicInteger(0)
        assertFailsWith<StatusRuntimeException> {
            GrpcCall.withRetry(maxAttempts = 2, initialBackoffMs = 1L) {
                attempts.incrementAndGet()
                throw Status.UNAVAILABLE.asRuntimeException()
            }
        }
        assertEquals(2, attempts.get())
    }

    @Test
    fun `classifies only transient statuses as retryable`() {
        assertTrue(GrpcCall.isRetryable(Status.Code.UNAVAILABLE))
        assertTrue(GrpcCall.isRetryable(Status.Code.DEADLINE_EXCEEDED))
        assertFalse(GrpcCall.isRetryable(Status.Code.NOT_FOUND))
        assertFalse(GrpcCall.isRetryable(Status.Code.INVALID_ARGUMENT))
    }
}
