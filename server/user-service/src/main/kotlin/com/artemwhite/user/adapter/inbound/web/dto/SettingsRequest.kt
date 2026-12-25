package com.artemwhite.user.adapter.inbound.web.dto

data class SettingsRequest(
    val trajectoryTypes: List<String>? = null,
    val trajectoryCount: Int? = null,
    val objectPercents: Map<String, Int>? = null,
    val filterCategories: List<String>? = null,
    val filterStatus: String? = null,
)
