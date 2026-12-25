package com.artemwhite.user.adapter.outbound.persistence.adapters

import com.artemwhite.user.adapter.outbound.persistence.mappers.toDomain
import com.artemwhite.user.adapter.outbound.persistence.mappers.toEntity
import com.artemwhite.user.adapter.outbound.persistence.repositories.DisplaySettingsJpaRepository
import com.artemwhite.user.domain.models.DisplaySettings
import com.artemwhite.user.domain.ports.outbound.DisplaySettingsRepository
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

@Component
class DisplaySettingsRepositoryAdapter(
    private val jpaRepository: DisplaySettingsJpaRepository,
    private val jsonMapper: JsonMapper,
) : DisplaySettingsRepository {
    override fun findByUserId(userId: UUID): DisplaySettings? =
        jpaRepository.findByUserId(userId)?.toDomain(jsonMapper)

    override fun save(settings: DisplaySettings): DisplaySettings =
        jpaRepository.save(settings.toEntity(jsonMapper)).toDomain(jsonMapper)
}
