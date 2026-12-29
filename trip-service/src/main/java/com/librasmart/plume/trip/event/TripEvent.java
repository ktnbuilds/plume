package com.librasmart.plume.trip.event;

import com.librasmart.plume.trip.entity.EventType;

import java.time.Instant;
import java.util.UUID;

public sealed interface TripEvent permits TripRequested {
    UUID tripId();
    Instant occurredAt();
    EventType eventType();
}