package com.artemwhite.user.adapter.outbound.persistence.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "display_settings")
class DisplaySettingsEntity(
    @Id
    val id: UUID,
    @Column(name = "user_id", nullable = false, unique = true)
    var userId: UUID,
    @Column(name = "settings", nullable = false)
    var settings: String,
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant,
)
