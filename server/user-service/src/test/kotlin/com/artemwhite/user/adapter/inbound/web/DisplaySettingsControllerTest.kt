package com.artemwhite.user.adapter.inbound.web

import com.artemwhite.user.adapter.inbound.web.dto.SettingsRequest
import com.artemwhite.user.application.usecase.GetDisplaySettingsUseCase
import com.artemwhite.user.application.usecase.SaveDisplaySettingsUseCase
import com.artemwhite.user.domain.ports.outbound.Clock
import com.artemwhite.user.testutil.FakeDisplaySettingsRepository
import com.artemwhite.user.testutil.UserFixtures.NOW
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.UUID

class DisplaySettingsControllerTest {
    private val repository = FakeDisplaySettingsRepository()
    private val clock = Clock { NOW }
    private val controller =
        DisplaySettingsController(
            getDisplaySettings = GetDisplaySettingsUseCase(repository, clock),
            saveDisplaySettings = SaveDisplaySettingsUseCase(repository, clock),
        )

    @Test
    fun `get returns defaults for a user with no stored settings`() {
        val response = controller.get(UUID.randomUUID())

        assertThat(response.trajectoryTypes).containsExactly("PLANET", "ASTEROID", "COMET")
        assertThat(response.trajectoryCount).isEqualTo(60)
        assertThat(response.objectPercents)
            .containsExactlyInAnyOrderEntriesOf(
                mapOf("ASTEROID" to 100, "COMET" to 100, "MOON" to 100, "SATELLITE" to 100),
            )
        assertThat(response.filterCategories).isEmpty()
        assertThat(response.filterStatus).isNull()
    }

    @Test
    fun `put creates and returns the stored settings`() {
        val userId = UUID.randomUUID()
        val request =
            SettingsRequest(
                trajectoryTypes = listOf("PLANET", "ASTEROID"),
                trajectoryCount = 30,
                objectPercents = mapOf("ASTEROID" to 70, "COMET" to 80),
                filterCategories = listOf("SATELLITE"),
                filterStatus = "ACTIVE",
            )

        val response = controller.save(userId, request)

        assertThat(response.trajectoryTypes).containsExactly("PLANET", "ASTEROID")
        assertThat(response.trajectoryCount).isEqualTo(30)
        assertThat(response.objectPercents).containsExactlyInAnyOrderEntriesOf(mapOf("ASTEROID" to 70, "COMET" to 80))
        assertThat(response.filterCategories).containsExactly("SATELLITE")
        assertThat(response.filterStatus).isEqualTo("ACTIVE")
    }

    @Test
    fun `put replaces existing settings for a user`() {
        val userId = UUID.randomUUID()
        controller.save(userId, SettingsRequest(trajectoryTypes = listOf("PLANET"), trajectoryCount = 5))

        val response = controller.save(userId, SettingsRequest(trajectoryCount = 25))

        assertThat(response.trajectoryTypes).containsExactly("PLANET", "ASTEROID", "COMET")
        assertThat(response.trajectoryCount).isEqualTo(25)
    }

    @Test
    fun `put rejects an unknown trajectory type`() {
        assertThatThrownBy {
            controller.save(UUID.randomUUID(), SettingsRequest(trajectoryTypes = listOf("SUN")))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `put rejects an unknown object category`() {
        assertThatThrownBy {
            controller.save(UUID.randomUUID(), SettingsRequest(filterCategories = listOf("BLACK_HOLE")))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `put rejects a percent outside 0 to 100`() {
        assertThatThrownBy {
            controller.save(UUID.randomUUID(), SettingsRequest(objectPercents = mapOf("ASTEROID" to 150)))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
