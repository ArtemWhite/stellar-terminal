package com.artemwhite.user.domain

import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.models.TrajectoryType
import com.artemwhite.user.testutil.UserFixtures.LATER
import com.artemwhite.user.testutil.UserFixtures.NOW
import com.artemwhite.user.testutil.UserFixtures.displaySettings
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.UUID

class DisplaySettingsTest {
    @Test
    fun `rejects a negative trajectory count at creation`() {
        assertThatThrownBy {
            DisplaySettings.create(
                id = UUID.randomUUID(),
                userId = UUID.randomUUID(),
                trajectoryTypes = DisplaySettings.DEFAULT_TRAJECTORY_TYPES,
                trajectoryCount = -1,
                objectPercents = DisplaySettings.DEFAULT_OBJECT_PERCENTS,
                filterCategories = DisplaySettings.DEFAULT_FILTER_CATEGORIES,
                filterStatus = null,
                now = NOW,
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `rejects a percent outside 0 to 100`() {
        assertThatThrownBy {
            displaySettings(userId = UUID.randomUUID(), objectPercents = mapOf(TrajectoryType.ASTEROID to 101))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `rejects a percent key that is not allowed`() {
        assertThatThrownBy {
            displaySettings(userId = UUID.randomUUID(), objectPercents = mapOf(TrajectoryType.PLANET to 50))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `replaces fields and updates the timestamp`() {
        val settings = displaySettings(userId = UUID.randomUUID())

        settings.replace(
            trajectoryTypes = setOf(TrajectoryType.MOON),
            trajectoryCount = 12,
            objectPercents = mapOf(TrajectoryType.MOON to 40),
            filterCategories = emptySet(),
            filterStatus = null,
            now = LATER,
        )

        assertThat(settings.trajectoryTypes).isEqualTo(setOf(TrajectoryType.MOON))
        assertThat(settings.trajectoryCount).isEqualTo(12)
        assertThat(settings.updatedAt).isEqualTo(LATER)
    }
}
