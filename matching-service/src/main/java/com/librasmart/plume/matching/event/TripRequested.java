package com.librasmart.plume.matching.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.librasmart.plume.matching.entity.Location;

import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TripRequested(
        UUID eventId,
        UUID tripId,
        UUID riderId,
        Location pickupLocation,
        Location dropoffLocation,
        Instant requestedAt
) implements TripEvent { }
