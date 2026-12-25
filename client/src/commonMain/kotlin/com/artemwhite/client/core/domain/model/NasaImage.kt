package com.artemwhite.client.core.domain.model

/** Найденное изображение NASA для показа в карточке объекта. */
data class NasaImage(
    val title: String,
    val description: String,
    val imageUrl: String,
)
