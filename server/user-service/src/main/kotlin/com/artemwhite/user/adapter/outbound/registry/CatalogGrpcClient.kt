package com.artemwhite.user.adapter.outbound.registry

import com.artemwhite.shared.grpc.GetObjectRequest
import com.artemwhite.shared.grpc.GrpcCall
import com.artemwhite.shared.grpc.ObjectRegistryServiceGrpc
import com.artemwhite.shared.grpc.toDomain
import com.artemwhite.shared.model.ObjectRef
import com.artemwhite.user.domain.exceptions.ObjectNotFoundException
import com.artemwhite.user.domain.ports.outbound.ObjectRegistryClient
import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.util.UUID
import java.util.concurrent.TimeUnit

@Component
class CatalogGrpcClient(
    @Value("\${user.catalog.grpc.host:localhost}") host: String,
    @Value("\${user.catalog.grpc.port:9090}") port: Int,
) : ObjectRegistryClient {
    private val channel: ManagedChannel = ManagedChannelBuilder.forAddress(host, port).usePlaintext().build()
    private val stub = ObjectRegistryServiceGrpc.newBlockingStub(channel)
    private val log = LoggerFactory.getLogger(CatalogGrpcClient::class.java)

    override fun getObject(objectId: UUID): ObjectRef {
        val request = GetObjectRequest.newBuilder().setObjectId(objectId.toString()).build()
        return try {
            GrpcCall.withRetry(MAX_ATTEMPTS, INITIAL_BACKOFF_MS) {
                val response =
                    stub.withDeadlineAfter(DEADLINE_MS, TimeUnit.MILLISECONDS)
                        .getObject(request)
                response.getObject().toDomain()
            }
        } catch (e: StatusRuntimeException) {
            throw translate(e, objectId)
        }
    }

    private fun translate(
        e: StatusRuntimeException,
        objectId: UUID,
    ): RuntimeException =
        if (e.status.code == Status.Code.NOT_FOUND) {
            log.debug("Object {} not found in catalog", objectId)
            ObjectNotFoundException(objectId)
        } else {
            log.warn("Catalog gRPC call failed: {}", e.status)
            e
        }

    @PreDestroy
    fun shutdown() {
        channel.shutdown()
    }

    companion object {
        private const val DEADLINE_MS = 5_000L
        private const val MAX_ATTEMPTS = 3
        private const val INITIAL_BACKOFF_MS = 100L
    }
}
