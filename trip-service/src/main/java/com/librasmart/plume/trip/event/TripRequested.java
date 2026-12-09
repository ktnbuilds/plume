package com.librasmart.plume.trip.event;

import com.librasmart.plume.trip.entity.Location;

import java.time.Instant;
import java.util.UUID;

public record TripRequested(
        UUID tripId,
        UUID riderId,
        Location pickupLocation,
        Location dropoffLocation,
        Instant requestedAt
) {}