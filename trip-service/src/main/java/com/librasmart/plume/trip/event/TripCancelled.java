package com.librasmart.plume.trip.event;

import com.librasmart.plume.trip.entity.EventType;

import java.time.Instant;
import java.util.UUID;

public record TripCancelled(
        UUID tripId,
        UUID riderId,
        UUID driverId,
        Instant occurredAt
) implements TripEvent {
    @Override
    public EventType eventType() { return EventType.TRIP_CANCELLED; }
}