package com.artemwhite.user.application.usecase

import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.user.application.command.SaveDisplaySettingsCommand
import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.models.TrajectoryType
import com.artemwhite.user.domain.ports.outbound.Clock
import com.artemwhite.user.testutil.FakeDisplaySettingsRepository
import com.artemwhite.user.testutil.UserFixtures.NOW
import com.artemwhite.user.testutil.UserFixtures.displaySettings
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.UUID

class SaveDisplaySettingsUseCaseTest {
    private val repository = FakeDisplaySettingsRepository()
    private val clock = Clock { NOW }
    private val useCase = SaveDisplaySettingsUseCase(repository, clock)

    @Test
    fun `creates settings for a new user`() {
        val userId = UUID.randomUUID()

        val saved =
            useCase.execute(
                SaveDisplaySettingsCommand(
                    userId = userId,
                    trajectoryTypes = setOf(TrajectoryType.PLANET, TrajectoryType.MOON),
                    trajectoryCount = 42,
                    objectPercents = mapOf(TrajectoryType.ASTEROID to 50),
                    filterCategories = emptySet(),
                    filterStatus = ObjectStatus.ACTIVE,
                ),
            )

        assertThat(saved.userId).isEqualTo(userId)
        assertThat(saved.trajectoryTypes).isEqualTo(setOf(TrajectoryType.PLANET, TrajectoryType.MOON))
        assertThat(saved.trajectoryCount).isEqualTo(42)
        assertThat(saved.objectPercents).isEqualTo(mapOf(TrajectoryType.ASTEROID to 50))
        assertThat(saved.filterStatus).isEqualTo(ObjectStatus.ACTIVE)
        assertThat(repository.findByUserId(userId)).isSameAs(saved)
    }

    @Test
    fun `fills defaults for omitted fields on create`() {
        val userId = UUID.randomUUID()

        val saved =
            useCase.execute(
                SaveDisplaySettingsCommand(
                    userId = userId,
                    trajectoryTypes = null,
                    trajectoryCount = null,
                    objectPercents = null,
                    filterCategories = null,
                    filterStatus = null,
                ),
            )

        assertThat(saved.trajectoryTypes).isEqualTo(DisplaySettings.DEFAULT_TRAJECTORY_TYPES)
        assertThat(saved.trajectoryCount).isEqualTo(DisplaySettings.DEFAULT_TRAJECTORY_COUNT)
        assertThat(saved.objectPercents).isEqualTo(DisplaySettings.DEFAULT_OBJECT_PERCENTS)
        assertThat(saved.filterCategories).isEmpty()
        assertThat(saved.filterStatus).isNull()
    }

    @Test
    fun `replaces existing settings for a user`() {
        val userId = UUID.randomUUID()
        val existing = displaySettings(userId = userId)
        repository.save(existing)

        val updated =
            useCase.execute(
                SaveDisplaySettingsCommand(
                    userId = userId,
                    trajectoryTypes = setOf(TrajectoryType.COMET),
                    trajectoryCount = 10,
                    objectPercents = mapOf(TrajectoryType.COMET to 25),
                    filterCategories = emptySet(),
                    filterStatus = ObjectStatus.STALE,
                ),
            )

        assertThat(updated.id).isEqualTo(existing.id)
        assertThat(updated.trajectoryTypes).isEqualTo(setOf(TrajectoryType.COMET))
        assertThat(updated.trajectoryCount).isEqualTo(10)
        assertThat(updated.objectPercents).isEqualTo(mapOf(TrajectoryType.COMET to 25))
        assertThat(updated.filterStatus).isEqualTo(ObjectStatus.STALE)
        assertThat(repository.findByUserId(userId)).isSameAs(updated)
    }

    @Test
    fun `rejects a negative trajectory count`() {
        assertThatThrownBy {
            useCase.execute(
                SaveDisplaySettingsCommand(
                    userId = UUID.randomUUID(),
                    trajectoryTypes = null,
                    trajectoryCount = -1,
                    objectPercents = null,
                    filterCategories = null,
                    filterStatus = null,
                ),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `rejects a percent outside 0 to 100`() {
        assertThatThrownBy {
            useCase.execute(
                SaveDisplaySettingsCommand(
                    userId = UUID.randomUUID(),
                    trajectoryTypes = null,
                    trajectoryCount = null,
                    objectPercents = mapOf(TrajectoryType.ASTEROID to 150),
                    filterCategories = null,
                    filterStatus = null,
                ),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `rejects a percent key that is not a supported object type`() {
        assertThatThrownBy {
            useCase.execute(
                SaveDisplaySettingsCommand(
                    userId = UUID.randomUUID(),
                    trajectoryTypes = null,
                    trajectoryCount = null,
                    objectPercents = mapOf(TrajectoryType.PLANET to 50),
                    filterCategories = null,
                    filterStatus = null,
                ),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
