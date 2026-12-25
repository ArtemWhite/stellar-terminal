package com.artemwhite.user.adapter.inbound.web.dto

data class SettingsResponse(
    val trajectoryTypes: List<String>,
    val trajectoryCount: Int,
    val objectPercents: Map<String, Int>,
    val filterCategories: List<String>,
    val filterStatus: String?,
)
