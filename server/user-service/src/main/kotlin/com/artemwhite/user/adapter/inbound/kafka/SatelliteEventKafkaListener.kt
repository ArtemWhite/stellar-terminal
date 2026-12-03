package com.artemwhite.user.adapter.inbound.kafka

import com.artemwhite.shared.model.enums.EventType
import com.artemwhite.shared.model.enums.ObjectStatus
import com.artemwhite.user.adapter.inbound.web.dto.SatelliteEventRequest
import com.artemwhite.user.adapter.inbound.web.mappers.toDomainEvent
import com.artemwhite.user.application.usecase.HandleSatelliteEventUseCase
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.util.UUID

@Component
@ConditionalOnProperty(name = ["user.kafka.enabled"], havingValue = "true", matchIfMissing = true)
class SatelliteEventKafkaListener(
    private val handleEvent: HandleSatelliteEventUseCase,
    private val jsonMapper: JsonMapper,
) {
    private val log = LoggerFactory.getLogger(SatelliteEventKafkaListener::class.java)

    @KafkaListener(topics = ["\${user.kafka.topic:satellite-events}"])
    fun onEvent(
        @Payload payload: String,
    ) {
        log.info("Received satellite event from Kafka")
        handleEvent.execute(deserialize(payload).toDomainEvent())
    }

    // Mirrors KafkaEventPublisher.serialize: objectId/status/type/occurredAt as JSON strings.
    private fun deserialize(payload: String): SatelliteEventRequest {
        val node = jsonMapper.readTree(payload)
        return SatelliteEventRequest(
            objectId = UUID.fromString(node.path("objectId").asString()),
            status = ObjectStatus.valueOf(node.path("status").asString()),
            type = EventType.valueOf(node.path("type").asString()),
            occurredAt = Instant.parse(node.path("occurredAt").asString()),
        )
    }
}
