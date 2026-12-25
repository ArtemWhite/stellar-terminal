package com.artemwhite.user.adapter.inbound.web

import com.artemwhite.user.adapter.inbound.web.dto.SettingsRequest
import com.artemwhite.user.adapter.inbound.web.dto.SettingsResponse
import com.artemwhite.user.adapter.inbound.web.mappers.toCommand
import com.artemwhite.user.adapter.inbound.web.mappers.toResponse
import com.artemwhite.user.application.usecase.GetDisplaySettingsUseCase
import com.artemwhite.user.application.usecase.SaveDisplaySettingsUseCase
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class DisplaySettingsController(
    private val getDisplaySettings: GetDisplaySettingsUseCase,
    private val saveDisplaySettings: SaveDisplaySettingsUseCase,
) {
    @GetMapping("/api/v1/users/{userId}/settings")
    fun get(
        @PathVariable userId: UUID,
    ): SettingsResponse = getDisplaySettings.execute(userId).toResponse()

    @PutMapping("/api/v1/users/{userId}/settings")
    fun save(
        @PathVariable userId: UUID,
        @RequestBody request: SettingsRequest,
    ): SettingsResponse = saveDisplaySettings.execute(request.toCommand(userId)).toResponse()
}
