package com.librasmart.plume.trip.event;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class TripEventProducer {

    public static final String TOPIC = "trip-events";

    private final KafkaTemplate<String, JsonNode> kafkaTemplate;

    public CompletableFuture<SendResult<String, JsonNode>> publish(String key, JsonNode payload) {
        return kafkaTemplate.send(TOPIC, key, payload);
    }
}
