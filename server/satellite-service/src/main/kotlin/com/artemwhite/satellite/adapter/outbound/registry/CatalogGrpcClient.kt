package com.artemwhite.satellite.adapter.outbound.registry

import com.artemwhite.satellite.domain.exceptions.ObjectNotFoundException
import com.artemwhite.satellite.domain.ports.outbound.ObjectRegistryClient
import com.artemwhite.shared.grpc.GetObjectRequest
import com.artemwhite.shared.grpc.GrpcCall
import com.artemwhite.shared.grpc.ObjectRegistryServiceGrpc
import com.artemwhite.shared.grpc.UpdateStatusRequest
import com.artemwhite.shared.grpc.toDomain
import com.artemwhite.shared.grpc.toGrpc
import com.artemwhite.shared.model.ObjectRef
import com.artemwhite.shared.model.enums.ObjectStatus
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
    @Value("\${satellite.catalog.grpc.host:localhost}") host: String,
    @Value("\${satellite.catalog.grpc.port:9090}") port: Int,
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

    override fun updateStatus(
        objectId: UUID,
        status: ObjectStatus,
    ) {
        val request =
            UpdateStatusRequest.newBuilder()
                .setObjectId(objectId.toString())
                .setStatus(status.toGrpc())
                .build()
        try {
            GrpcCall.withRetry(MAX_ATTEMPTS, INITIAL_BACKOFF_MS) {
                stub.withDeadlineAfter(DEADLINE_MS, TimeUnit.MILLISECONDS).updateStatus(request)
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
