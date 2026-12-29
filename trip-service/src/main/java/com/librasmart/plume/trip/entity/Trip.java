package com.librasmart.plume.trip.entity;

import com.librasmart.plume.trip.exception.InvalidTripStatusTransitionException;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "trips")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Trip {

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID riderId;

    private UUID driverId;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TripStatus status;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(
                name = "latitude",
                column = @Column(name = "pickup_latitude", nullable = false, updatable = false)
        ),
        @AttributeOverride(
                name = "longitude",
                column = @Column(name = "pickup_longitude", nullable = false, updatable = false)
        )
    })
    private Location pickupLocation;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(
                name = "latitude",
                column = @Column(name = "dropoff_latitude", nullable = false, updatable = false)
        ),
        @AttributeOverride(
                name = "longitude",
                column = @Column(name = "dropoff_longitude", nullable = false, updatable = false)
        )
    })
    private Location dropoffLocation;

    @Column(nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public Trip(UUID riderId, Location pickupLocation, Location dropoffLocation) {
        this.riderId = riderId;
        this.status = TripStatus.REQUESTED;
        this.pickupLocation = pickupLocation;
        this.dropoffLocation = dropoffLocation;
    }

    @PrePersist
    public void onCreate() {
        this.requestedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void transitionTo(TripStatus next) {
        if (next == TripStatus.ASSIGNED) {
            throw new IllegalArgumentException("Use assign(driverId) to move a trip to ASSIGNED");
        }
        moveTo(next);
    }

    public void assign(UUID driverId) {
        Objects.requireNonNull(driverId, "driverId must not be null");
        moveTo(TripStatus.ASSIGNED);
        this.driverId = driverId;
    }

    private void moveTo(TripStatus next) {
        Objects.requireNonNull(next, "next status must not be null");
        Set<TripStatus> allowed = status.allowedNext();
        if (!allowed.contains(next)) {
            throw new InvalidTripStatusTransitionException(status, next, allowed);
        }
        this.status = next;
    }
}
