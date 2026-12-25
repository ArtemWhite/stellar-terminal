package com.artemwhite.shared.model

import java.util.UUID

/**
 * Детерминированные идентификаторы объектов каталога для спутников CelesTrak.
 *
 * catalog-service и satellite-service — отдельные сервисы, но объект каталога
 * (SpaceObject) и запись спутника (Satellite) обязаны ссылаться на один и тот же
 * UUID. Резолвить его через gRPC по sourceId нечем: ObjectRegistryService умеет
 * только GetObject по object_id. Поэтому id выводится детерминированно из NORAD id —
 * оба сервиса вычисляют одинаковый UUID, и синк/авторегистрация остаются
 * идемпотентными без лишнего RPC-вызова.
 */
object NoradIds {
    private const val NAMESPACE = "celestrak:norad:"

    fun toObjectId(noradId: Int): UUID =
        UUID.nameUUIDFromBytes("$NAMESPACE$noradId".toByteArray(Charsets.UTF_8))
}
