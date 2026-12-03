package com.artemwhite.catalog.adapter.inbound.grpc

import io.grpc.Server
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import java.util.concurrent.TimeUnit

@Component
class GrpcServerConfiguration(
    private val registryService: ObjectRegistryGrpcService,
    @Value("\${grpc.server.port:9090}") private val port: Int,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(GrpcServerConfiguration::class.java)

    @Volatile
    private var server: Server? = null

    override fun start() {
        val started =
            NettyServerBuilder.forPort(port)
                .addService(registryService)
                .build()
                .start()
        server = started
        log.info("gRPC server started on port {}", port)
    }

    override fun stop() {
        val current = server ?: return
        current.shutdown().awaitTermination(GRACEFUL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        log.info("gRPC server stopped")
    }

    override fun isRunning(): Boolean = server?.let { !it.isShutdown && !it.isTerminated } ?: false

    override fun getPhase(): Int = 0

    companion object {
        private const val GRACEFUL_TIMEOUT_SECONDS = 5L
    }
}
