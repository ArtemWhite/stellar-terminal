package com.artemwhite.client.core.application.port

import com.artemwhite.client.core.domain.model.NasaImage

/** Исходящий порт поиска изображений объекта (NASA Image & Video Library). */
interface ImageGateway {
    suspend fun searchImage(query: String): NasaImage?
}
