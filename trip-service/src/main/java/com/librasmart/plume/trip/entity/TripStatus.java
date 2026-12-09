package com.librasmart.plume.trip.entity;

import java.util.Set;

public enum TripStatus {
    REQUESTED, ASSIGNED, IN_PROGRESS, COMPLETED, CANCELLED, NO_DRIVERS_AVAILABLE;

    public Set<TripStatus> allowedNext() {
        return switch (this) {
            case REQUESTED -> Set.of(ASSIGNED, CANCELLED, NO_DRIVERS_AVAILABLE);
            case ASSIGNED -> Set.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> Set.of(COMPLETED);
            case COMPLETED, CANCELLED, NO_DRIVERS_AVAILABLE -> Set.of();
        };
    }
}
