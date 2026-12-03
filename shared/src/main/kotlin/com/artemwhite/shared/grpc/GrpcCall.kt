package com.artemwhite.shared.grpc

import io.grpc.Status
import io.grpc.StatusRuntimeException

/**
 * Retry helper for transient gRPC failures. Only a small, well-defined set of
 * status codes is worth retrying: an unavailable peer or an expired deadline.
 * Everything else (validation, not-found, permission denied) propagates to the
 * caller immediately.
 */
object GrpcCall {
    private const val MAX_BACKOFF_MS = 5_000L

    fun isRetryable(code: Status.Code): Boolean =
        code == Status.Code.UNAVAILABLE || code == Status.Code.DEADLINE_EXCEEDED

    fun <T> withRetry(
        maxAttempts: Int,
        initialBackoffMs: Long,
        action: () -> T,
    ): T {
        var attempt = 0
        var backoffMs = initialBackoffMs
        while (true) {
            try {
                return action()
            } catch (e: StatusRuntimeException) {
                if (!isRetryable(e.status.code) || ++attempt >= maxAttempts) throw e
                Thread.sleep(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
            }
        }
    }
}
