package com.librasmart.plume.matching.listener;

import com.librasmart.plume.matching.event.TripEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TripEventListener {

    @KafkaListener(topics = "trip-events")
    public void consume(TripEvent event) {
        System.out.println("Received trip event: " + event);
    }
}