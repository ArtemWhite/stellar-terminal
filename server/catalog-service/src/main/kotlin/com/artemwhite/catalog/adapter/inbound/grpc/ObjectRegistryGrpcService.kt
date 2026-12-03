package com.artemwhite.catalog.adapter.inbound.grpc

import com.artemwhite.catalog.application.usecase.GetObjectUseCase
import com.artemwhite.catalog.application.usecase.UpdateObjectStatusUseCase
import com.artemwhite.catalog.domain.exceptions.ObjectNotFoundException
import com.artemwhite.shared.grpc.GetObjectRequest
import com.artemwhite.shared.grpc.GetObjectResponse
import com.artemwhite.shared.grpc.ObjectRef
import com.artemwhite.shared.grpc.ObjectRegistryServiceGrpc
import com.artemwhite.shared.grpc.ObjectStatus
import com.artemwhite.shared.grpc.UpdateStatusRequest
import com.artemwhite.shared.grpc.UpdateStatusResponse
import com.artemwhite.shared.grpc.toDomain
import com.artemwhite.shared.grpc.toGrpc
import io.grpc.Status
import io.grpc.stub.StreamObserver
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ObjectRegistryGrpcService(
    private val getObject: GetObjectUseCase,
    private val updateStatus: UpdateObjectStatusUseCase,
) : ObjectRegistryServiceGrpc.ObjectRegistryServiceImplBase() {
    private val log = LoggerFactory.getLogger(ObjectRegistryGrpcService::class.java)

    override fun getObject(
        request: GetObjectRequest,
        responseObserver: StreamObserver<GetObjectResponse>,
    ) {
        val id = parseId(request.objectId)
        if (id == null) {
            responseObserver.onError(invalidArgument(request.objectId))
            return
        }
        try {
            val obj = getObject.execute(id)
            responseObserver.onNext(
                GetObjectResponse.newBuilder()
                    .setObject(
                        ObjectRef.newBuilder()
                            .setObjectId(obj.id.toString())
                            .setName(obj.name)
                            .setCategory(obj.category.toGrpc())
                            .build(),
                    )
                    .build(),
            )
            responseObserver.onCompleted()
        } catch (e: ObjectNotFoundException) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.message).asRuntimeException())
        } catch (e: Exception) {
            log.error("Unexpected error serving GetObject({})", request.objectId, e)
            responseObserver.onError(Status.INTERNAL.withDescription("Internal error").asRuntimeException())
        }
    }

    override fun updateStatus(
        request: UpdateStatusRequest,
        responseObserver: StreamObserver<UpdateStatusResponse>,
    ) {
        val id = parseId(request.objectId)
        if (id == null) {
            responseObserver.onError(invalidArgument(request.objectId))
            return
        }
        if (request.status == ObjectStatus.OBJECT_STATUS_UNSPECIFIED) {
            responseObserver.onError(
                Status.INVALID_ARGUMENT.withDescription("status must be specified").asRuntimeException(),
            )
            return
        }
        try {
            val saved = updateStatus.execute(id, request.status.toDomain())
            responseObserver.onNext(
                UpdateStatusResponse.newBuilder()
                    .setObjectId(saved.id.toString())
                    .setStatus(saved.status.toGrpc())
                    .build(),
            )
            responseObserver.onCompleted()
        } catch (e: ObjectNotFoundException) {
            responseObserver.onError(Status.NOT_FOUND.withDescription(e.message).asRuntimeException())
        } catch (e: Exception) {
            log.error("Unexpected error serving UpdateStatus({})", request.objectId, e)
            responseObserver.onError(Status.INTERNAL.withDescription("Internal error").asRuntimeException())
        }
    }

    private fun parseId(value: String): UUID? =
        try {
            UUID.fromString(value)
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun invalidArgument(value: String): RuntimeException =
        Status.INVALID_ARGUMENT.withDescription("Malformed object id '$value'").asRuntimeException()
}
