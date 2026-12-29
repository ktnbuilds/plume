package com.librasmart.plume.matching.listener;

import com.librasmart.plume.matching.event.TripCancelled;
import com.librasmart.plume.matching.event.TripEvent;
import com.librasmart.plume.matching.event.TripRequested;
import com.librasmart.plume.matching.event.UnknownTripEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TripEventListener {

    @KafkaListener(topics = "trip-events")
    public void consume(TripEvent event) {
        switch (event) {
            case TripRequested e   -> log.info("Trip requested: tripId={}", e.tripId());
            case TripCancelled e   -> log.info("Trip cancelled: tripId={}", e.tripId());
            case UnknownTripEvent e -> log.warn("Ignoring unknown event type {} for trip {}", e.eventType(), e.tripId());
        }
    }
}