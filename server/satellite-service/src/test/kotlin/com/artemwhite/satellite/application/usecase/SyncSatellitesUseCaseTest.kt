package com.artemwhite.satellite.application.usecase

import com.artemwhite.satellite.domain.exceptions.ObjectNotFoundException
import com.artemwhite.satellite.domain.models.ActiveTle
import com.artemwhite.satellite.domain.ports.outbound.Clock
import com.artemwhite.satellite.domain.ports.outbound.EventPublisher
import com.artemwhite.satellite.domain.ports.outbound.ObjectRegistryClient
import com.artemwhite.satellite.domain.ports.outbound.PositionCalculator
import com.artemwhite.satellite.domain.ports.outbound.TleProvider
import com.artemwhite.satellite.testutil.FakeObjectRegistryClient
import com.artemwhite.satellite.testutil.FakeSatelliteRepository
import com.artemwhite.satellite.testutil.SatelliteFixtures.NOW
import com.artemwhite.satellite.testutil.SatelliteFixtures.SAMPLE_POSITION
import com.artemwhite.satellite.testutil.SatelliteFixtures.activeTle
import com.artemwhite.satellite.testutil.SatelliteFixtures.satellite
import com.artemwhite.shared.model.NoradIds
import com.artemwhite.shared.model.ObjectRef
import com.artemwhite.shared.model.SatelliteEvent
import com.artemwhite.shared.model.enums.EventType
import com.artemwhite.shared.model.enums.ObjectStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.UUID

class SyncSatellitesUseCaseTest {
    private val repository = FakeSatelliteRepository()
    private val registry = FakeObjectRegistryClient()
    private val clock = Clock { NOW }
    private val published = mutableListOf<SatelliteEvent>()

    private val okCalculator = PositionCalculator { _, _ -> SAMPLE_POSITION }

    private fun useCase(
        tles: List<ActiveTle>,
        calculator: PositionCalculator,
    ) = SyncSatellitesUseCase(
        repository = repository,
        tleProvider = TleProvider { tles },
        calculator = calculator,
        registry = registry,
        eventPublisher = EventPublisher { published += it },
        clock = clock,
        parallelism = 8,
    )

    @Test
    fun `updates every satellite present in the fresh TLE set`() {
        val sat1 = satellite(UUID.randomUUID(), 25544)
        val sat2 = satellite(UUID.randomUUID(), 25545)
        repository.saveSatellite(sat1)
        repository.saveSatellite(sat2)

        val report = useCase(listOf(activeTle(25544), activeTle(25545)), okCalculator).sync()

        assertThat(report.updated).isEqualTo(2)
        assertThat(report.failed).isZero()
        assertThat(report.decayed).isZero()
        assertThat(repository.findTle(sat1.objectId)).isNotNull
        assertThat(repository.findTle(sat2.objectId)).isNotNull
        assertThat(repository.findSnapshots(sat1.objectId, 0, 10).items).hasSize(1)
        assertThat(repository.findSnapshots(sat2.objectId, 0, 10).items).hasSize(1)
    }

    @Test
    fun `marks a missing ACTIVE satellite as decayed and publishes an event`() {
        val present = satellite(UUID.randomUUID(), 25544)
        val missing = satellite(UUID.randomUUID(), 25545)
        repository.saveSatellite(present)
        repository.saveSatellite(missing)

        val report = useCase(listOf(activeTle(25544)), okCalculator).sync()

        assertThat(report.decayed).isEqualTo(1)
        assertThat(report.updated).isEqualTo(1)
        assertThat(repository.findSatellite(missing.objectId)!!.status).isEqualTo(ObjectStatus.DECAYED)
        assertThat(registry.statusUpdates).containsExactly(missing.objectId to ObjectStatus.DECAYED)
        assertThat(published).hasSize(1)
        assertThat(published[0].objectId).isEqualTo(missing.objectId)
        assertThat(published[0].type).isEqualTo(EventType.DECAYED)
        assertThat(published[0].status).isEqualTo(ObjectStatus.DECAYED)
        assertThat(published[0].occurredAt).isEqualTo(NOW)
    }

    @Test
    fun `leaves an already decayed missing satellite untouched`() {
        val decayed = satellite(UUID.randomUUID(), 25545, ObjectStatus.DECAYED)
        repository.saveSatellite(decayed)

        val report = useCase(emptyList(), okCalculator).sync()

        assertThat(report.decayed).isZero()
        assertThat(registry.statusUpdates).isEmpty()
        assertThat(published).isEmpty()
        assertThat(repository.findSatellite(decayed.objectId)!!.status).isEqualTo(ObjectStatus.DECAYED)
    }

    @Test
    fun `counts a failed propagation and continues without persisting it`() {
        val ok = satellite(UUID.randomUUID(), 25544)
        val bad = satellite(UUID.randomUUID(), 25545)
        repository.saveSatellite(ok)
        repository.saveSatellite(bad)

        val calculator =
            PositionCalculator { tle, _ ->
                if (tle.line1.contains("25545")) throw RuntimeException("boom")
                SAMPLE_POSITION
            }

        val report = useCase(listOf(activeTle(25544), activeTle(25545)), calculator).sync()

        assertThat(report.updated).isEqualTo(1)
        assertThat(report.failed).isEqualTo(1)
        assertThat(report.decayed).isZero()
        // Propagate runs before persist, so the malformed TLE is never stored.
        assertThat(repository.findTle(bad.objectId)).isNull()
        assertThat(repository.findSnapshots(bad.objectId, 0, 10).items).isEmpty()
        assertThat(repository.findTle(ok.objectId)).isNotNull
    }

    @Test
    fun `aborts sync without decaying anything when the TLE source is unavailable`() {
        val tracked = satellite(UUID.randomUUID(), 25544)
        repository.saveSatellite(tracked)

        val failing =
            SyncSatellitesUseCase(
                repository = repository,
                tleProvider = TleProvider { throw RuntimeException("CelesTrak down") },
                calculator = okCalculator,
                registry = registry,
                eventPublisher = EventPublisher { published += it },
                clock = clock,
                parallelism = 8,
            )

        val report = failing.sync()

        assertThat(report.updated).isZero()
        assertThat(report.failed).isZero()
        assertThat(report.decayed).isZero()
        assertThat(repository.findSatellite(tracked.objectId)!!.status).isEqualTo(ObjectStatus.ACTIVE)
        assertThat(registry.statusUpdates).isEmpty()
        assertThat(published).isEmpty()
    }

    @Test
    fun `auto-registers satellites missing from the table with a deterministic objectId`() {
        val report = useCase(listOf(activeTle(25544), activeTle(25545)), okCalculator).sync()

        assertThat(report.updated).isEqualTo(2)
        assertThat(report.failed).isZero()
        assertThat(report.decayed).isZero()

        val registered = repository.findAll()
        assertThat(registered).hasSize(2)
        assertThat(registered.map { it.noradId }).containsExactlyInAnyOrder(25544, 25545)
        assertThat(registered.map { it.objectId }).containsExactlyInAnyOrder(
            NoradIds.toObjectId(25544),
            NoradIds.toObjectId(25545),
        )
        assertThat(repository.findTle(NoradIds.toObjectId(25544))).isNotNull
        assertThat(repository.findSnapshots(NoradIds.toObjectId(25544), 0, 10).items).hasSize(1)
    }

    @Test
    fun `does not duplicate a satellite that is already registered`() {
        val existing = satellite(UUID.randomUUID(), 25544)
        repository.saveSatellite(existing)

        val report = useCase(listOf(activeTle(25544), activeTle(25545)), okCalculator).sync()

        assertThat(report.updated).isEqualTo(2)
        assertThat(repository.findAll()).hasSize(2)
        // Существующий спутник сохранил свой (админский) objectId, а не пересоздался.
        assertThat(repository.findSatellite(existing.objectId)).isNotNull
        assertThat(repository.findSatellite(NoradIds.toObjectId(25544))).isNull()
    }

    @Test
    fun `isolates a failed registry update so it does not crash the sync`() {
        val missing = satellite(UUID.randomUUID(), 25545)
        repository.saveSatellite(missing)
        val failingRegistry =
            object : ObjectRegistryClient {
                override fun getObject(objectId: UUID): ObjectRef = throw ObjectNotFoundException(objectId)

                override fun updateStatus(
                    objectId: UUID,
                    status: ObjectStatus,
                ) {
                    throw RuntimeException("registry down")
                }
            }

        val useCaseWithFailingRegistry =
            SyncSatellitesUseCase(
                repository = repository,
                tleProvider = TleProvider { emptyList() },
                calculator = okCalculator,
                registry = failingRegistry,
                eventPublisher = EventPublisher { published += it },
                clock = clock,
                parallelism = 8,
            )

        val report = useCaseWithFailingRegistry.sync()

        assertThat(report.failed).isEqualTo(1)
        assertThat(report.decayed).isZero()
        assertThat(repository.findSatellite(missing.objectId)!!.status).isEqualTo(ObjectStatus.DECAYED)
    }
}
