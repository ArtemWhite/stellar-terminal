package com.artemwhite.user.adapter.outbound.persistence.repositories

import com.artemwhite.user.adapter.outbound.persistence.entities.DisplaySettingsEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface DisplaySettingsJpaRepository : JpaRepository<DisplaySettingsEntity, UUID> {
    fun findByUserId(userId: UUID): DisplaySettingsEntity?
}
