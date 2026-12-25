package com.artemwhite.satellite.crossservice

import com.artemwhite.satellite.adapter.outbound.event.KafkaEventPublisher
import com.artemwhite.satellite.adapter.outbound.registry.CatalogGrpcClient
import com.artemwhite.satellite.application.usecase.SyncSatellitesUseCase
import com.artemwhite.satellite.domain.exceptions.ObjectNotFoundException
import com.artemwhite.satellite.domain.models.ActiveTle
import com.artemwhite.satellite.domain.ports.outbound.Clock
import com.artemwhite.satellite.domain.ports.outbound.PositionCalculator
import com.artemwhite.satellite.domain.ports.outbound.TleProvider
import com.artemwhite.satellite.testutil.FakeSatelliteRepository
import com.artemwhite.satellite.testutil.SatelliteFixtures.NOW
import com.artemwhite.satellite.testutil.SatelliteFixtures.SAMPLE_POSITION
import com.artemwhite.satellite.testutil.SatelliteFixtures.activeTle
import com.artemwhite.satellite.testutil.SatelliteFixtures.satellite
import com.artemwhite.shared.grpc.GetObjectRequest
import com.artemwhite.shared.grpc.GetObjectResponse
import com.artemwhite.shared.grpc.ObjectRegistryServiceGrpc
import com.artemwhite.shared.grpc.UpdateStatusRequest
import com.artemwhite.shared.grpc.UpdateStatusResponse
import io.grpc.Server
import io.grpc.Status
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import io.grpc.stub.StreamObserver
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.common.serialization.StringDeserializer
import org.apache.kafka.common.serialization.StringSerializer
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.kafka.core.DefaultKafkaProducerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import com.artemwhite.shared.grpc.ObjectCategory as GrpcObjectCategory
import com.artemwhite.shared.grpc.ObjectRef as GrpcObjectRef
import com.artemwhite.shared.grpc.ObjectStatus as GrpcObjectStatus
import com.artemwhite.shared.model.enums.ObjectStatus as DomainObjectStatus

/**
 * Cross-service scenario that exercises the real transport adapters end to end:
 *
 *  * catalog-service boundary — a real in-process gRPC server implements the
 *    `ObjectRegistryService` contract and the real [CatalogGrpcClient] (with its
 *    retry, deadline and NOT_FOUND mapping) talks to it over the wire;
 *  * user-service boundary — the real [KafkaEventPublisher] publishes a decay
 *    event to a real Kafka broker and a consumer parses it exactly the way
 *    user-service's `SatelliteEventKafkaListener` does.
 *
 * Everything runs in-process (no Docker), so it executes under `./gradlew test`.
 */
class CrossServiceIntegrationTest {
    private val jsonMapper: JsonMapper = JsonMapper.builder().build()
    private val clock = Clock { NOW }
    private val calculator = PositionCalculator { _, _ -> SAMPLE_POSITION }

    private lateinit var topic: String
    private lateinit var stub: CatalogGrpcStub
    private lateinit var server: Server
    private lateinit var registry: CatalogGrpcClient
    private lateinit var producerFactory: DefaultKafkaProducerFactory<String, String>
    private lateinit var publisher: KafkaEventPublisher
    private lateinit var repository: FakeSatelliteRepository

    @BeforeEach
    fun setUp() {
        // A fresh topic per test so a previous test's events cannot leak into this one.
        topic = "satellite-events-${UUID.randomUUID()}"
        broker.addTopics(topic)

        stub = CatalogGrpcStub()
        server = NettyServerBuilder.forPort(0).addService(stub).build().start()

        registry = CatalogGrpcClient("localhost", server.port)

        producerFactory =
            DefaultKafkaProducerFactory(
                mapOf(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG to broker.brokersAsString),
                StringSerializer(),
                StringSerializer(),
            )
        publisher = KafkaEventPublisher(KafkaTemplate(producerFactory), jsonMapper, topic)

        repository = FakeSatelliteRepository()
    }

    @AfterEach
    fun tearDown() {
        registry.shutdown()
        server.shutdown().awaitTermination(5, TimeUnit.SECONDS)
        producerFactory.destroy()
    }

    private fun useCase(tles: List<ActiveTle>): SyncSatellitesUseCase =
        SyncSatellitesUseCase(
            repository = repository,
            tleProvider = TleProvider { tles },
            calculator = calculator,
            registry = registry,
            eventPublisher = publisher,
            clock = clock,
            parallelism = 8,
        )

    @Test
    fun `getObject returns a catalog object over real gRPC`() {
        val objectId = UUID.randomUUID()
        stub.known[objectId] = grpcRef(objectId)

        val ref = registry.getObject(objectId)

        assertThat(ref.objectId).isEqualTo(objectId)
        assertThat(ref.name).isEqualTo("ISS")
        assertThat(ref.category.name).isEqualTo("SATELLITE")
    }

    @Test
    fun `getObject maps a NOT_FOUND response to ObjectNotFoundException`() {
        val unknownId = UUID.randomUUID()

        assertThatThrownBy { registry.getObject(unknownId) }
            .isInstanceOf(ObjectNotFoundException::class.java)
    }

    @Test
    fun `sync decays a missing satellite over gRPC and publishes the event over Kafka`() {
        val objectId = UUID.randomUUID()
        stub.known[objectId] = grpcRef(objectId)
        repository.saveSatellite(satellite(objectId, noradId = 25545))

        // user-service side: a consumer on the same topic, same wire contract.
        val consumer = newConsumer()
        try {
            // The fresh TLE set only covers 25544: 25545 is missing and must decay,
            // while 25544 is auto-registered and updated in the same run.
            val report = useCase(listOf(activeTle(25544))).sync()

            assertThat(report.decayed).isEqualTo(1)
            assertThat(report.updated).isEqualTo(1)
            assertThat(report.failed).isZero()
            assertThat(repository.findSatellite(objectId)!!.status).isEqualTo(DomainObjectStatus.DECAYED)
            // catalog-service recorded the decay through the real gRPC channel.
            assertThat(stub.statusUpdates)
                .containsExactly(objectId to GrpcObjectStatus.OBJECT_STATUS_DECAYED)

            // user-service would deserialize this exact payload.
            val record = pollRecord(consumer, topic, Duration.ofSeconds(10))
            assertThat(record).isNotNull()
            val node = jsonMapper.readTree(record!!.value())
            assertThat(node.path("objectId").asString()).isEqualTo(objectId.toString())
            assertThat(node.path("status").asString()).isEqualTo("DECAYED")
            assertThat(node.path("type").asString()).isEqualTo("DECAYED")
            assertThat(node.path("occurredAt").asString()).isEqualTo(NOW.toString())
        } finally {
            consumer.close()
        }
    }

    @Test
    fun `sync isolates a catalog NOT_FOUND so the decay is not published over Kafka`() {
        val objectId = UUID.randomUUID()
        // The object is unknown to catalog, so updateStatus returns NOT_FOUND.
        repository.saveSatellite(satellite(objectId, noradId = 25545))

        val consumer = newConsumer()
        try {
            val report = useCase(emptyList()).sync()

            assertThat(report.decayed).isZero()
            assertThat(report.failed).isEqualTo(1)
            // Local decay is applied before the remote call, so the row is still DECAYED…
            assertThat(repository.findSatellite(objectId)!!.status).isEqualTo(DomainObjectStatus.DECAYED)
            // …but no event ever reaches the user-service side.
            assertThat(pollRecord(consumer, topic, Duration.ofSeconds(3))).isNull()
        } finally {
            consumer.close()
        }
    }

    private fun newConsumer(): KafkaConsumer<String, String> {
        val props =
            mapOf(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to broker.brokersAsString,
                ConsumerConfig.GROUP_ID_CONFIG to "cross-service-${UUID.randomUUID()}",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG to "true",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java.name,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java.name,
            )
        return KafkaConsumer<String, String>(props)
    }

    private fun <K, V> pollRecord(
        consumer: KafkaConsumer<K, V>,
        topic: String,
        timeout: Duration,
    ): ConsumerRecord<K, V>? {
        consumer.subscribe(listOf(topic))
        val deadline = System.nanoTime() + timeout.toNanos()
        while (System.nanoTime() < deadline) {
            for (record in consumer.poll(Duration.ofMillis(500))) {
                if (record.topic() == topic) return record
            }
        }
        return null
    }

    private fun grpcRef(objectId: UUID): GrpcObjectRef =
        GrpcObjectRef.newBuilder()
            .setObjectId(objectId.toString())
            .setName("ISS")
            .setCategory(GrpcObjectCategory.OBJECT_CATEGORY_SATELLITE)
            .build()

    /** Minimal in-memory stand-in for catalog-service's ObjectRegistryGrpcService. */
    private class CatalogGrpcStub : ObjectRegistryServiceGrpc.ObjectRegistryServiceImplBase() {
        val known = ConcurrentHashMap<UUID, GrpcObjectRef>()
        val statusUpdates = CopyOnWriteArrayList<Pair<UUID, GrpcObjectStatus>>()

        override fun getObject(
            request: GetObjectRequest,
            responseObserver: StreamObserver<GetObjectResponse>,
        ) {
            val id = UUID.fromString(request.objectId)
            val obj = known[id]
            if (obj == null) {
                responseObserver.onError(Status.NOT_FOUND.withDescription("object $id not found").asRuntimeException())
                return
            }
            responseObserver.onNext(GetObjectResponse.newBuilder().setObject(obj).build())
            responseObserver.onCompleted()
        }

        override fun updateStatus(
            request: UpdateStatusRequest,
            responseObserver: StreamObserver<UpdateStatusResponse>,
        ) {
            val id = UUID.fromString(request.objectId)
            if (!known.containsKey(id)) {
                responseObserver.onError(Status.NOT_FOUND.withDescription("object $id not found").asRuntimeException())
                return
            }
            statusUpdates += id to request.status
            responseObserver.onNext(
                UpdateStatusResponse.newBuilder().setObjectId(id.toString()).setStatus(request.status).build(),
            )
            responseObserver.onCompleted()
        }
    }

    companion object {
        private lateinit var broker: EmbeddedKafkaKraftBroker

        @JvmStatic
        @BeforeAll
        fun startKafka() {
            broker = EmbeddedKafkaKraftBroker(1, 1)
            broker.afterPropertiesSet()
        }

        @JvmStatic
        @AfterAll
        fun stopKafka() {
            broker.destroy()
        }
    }
}
