package com.librasmart.plume.trip.dto;

import com.librasmart.plume.trip.entity.Location;
import com.librasmart.plume.trip.entity.Trip;
import com.librasmart.plume.trip.entity.TripStatus;

import java.time.Instant;
import java.util.UUID;

public record TripResponseDto(UUID id, UUID riderId, UUID driverId, TripStatus status, Location pickupLocation, Location dropoffLocation, Instant requestedAt, Instant updatedAt) {

    public static TripResponseDto from(Trip trip) {
        return new TripResponseDto(
                trip.getId(),
                trip.getRiderId(),
                trip.getDriverId(),
                trip.getStatus(),
                trip.getPickupLocation(),
                trip.getDropoffLocation(),
                trip.getRequestedAt(),
                trip.getUpdatedAt()
        );
    }
}
