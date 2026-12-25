package com.artemwhite.user.application.usecase

import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.ports.outbound.Clock
import com.artemwhite.user.testutil.FakeDisplaySettingsRepository
import com.artemwhite.user.testutil.UserFixtures.NOW
import com.artemwhite.user.testutil.UserFixtures.displaySettings
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.UUID

class GetDisplaySettingsUseCaseTest {
    private val repository = FakeDisplaySettingsRepository()
    private val useCase = GetDisplaySettingsUseCase(repository, Clock { NOW })

    @Test
    fun `returns the stored settings of a user`() {
        val userId = UUID.randomUUID()
        val stored = displaySettings(userId = userId)
        repository.save(stored)

        assertThat(useCase.execute(userId)).isSameAs(stored)
    }

    @Test
    fun `returns defaults when the user has no stored settings`() {
        val result = useCase.execute(UUID.randomUUID())

        assertThat(result.trajectoryTypes).isEqualTo(DisplaySettings.DEFAULT_TRAJECTORY_TYPES)
        assertThat(result.trajectoryCount).isEqualTo(DisplaySettings.DEFAULT_TRAJECTORY_COUNT)
        assertThat(result.objectPercents).isEqualTo(DisplaySettings.DEFAULT_OBJECT_PERCENTS)
        assertThat(result.filterCategories).isEmpty()
        assertThat(result.filterStatus).isNull()
    }
}
