package com.artemwhite.satellite.adapter.outbound.event

import com.artemwhite.satellite.domain.ports.outbound.EventPublisher
import com.artemwhite.shared.model.SatelliteEvent
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

@Component
class KafkaEventPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val jsonMapper: JsonMapper,
    @Value("\${satellite.event.topic:satellite-events}") private val topic: String,
) : EventPublisher {
    private val log = LoggerFactory.getLogger(KafkaEventPublisher::class.java)

    override fun publish(event: SatelliteEvent) {
        log.info("Publishing {} event for object {} to topic {}", event.type, event.objectId, topic)
        kafkaTemplate.send(topic, event.objectId.toString(), serialize(event))
            .whenComplete { _, error ->
                if (error != null) {
                    log.error("Failed to publish {} event for object {}", event.type, event.objectId, error)
                }
            }
    }

    // The wire format is a small, stable JSON contract shared with user-service:
    // {"objectId": "...", "status": "ACTIVE", "type": "DECAYED", "occurredAt": "2026-...Z"}.
    private fun serialize(event: SatelliteEvent): String {
        val node = jsonMapper.createObjectNode()
        node.put("objectId", event.objectId.toString())
        node.put("status", event.status.name)
        node.put("type", event.type.name)
        node.put("occurredAt", event.occurredAt.toString())
        return jsonMapper.writeValueAsString(node)
    }
}
