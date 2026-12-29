package com.librasmart.plume.trip.entity;

import com.librasmart.plume.trip.exception.InvalidTripStatusTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.util.UUID;

import static com.librasmart.plume.trip.util.TripTestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripTest {

    @Test
    @DisplayName("Should initialize a new trip with REQUESTED status and the supplied details")
    void constructor_newTrip_initializesTripWithRequestedStatusAndDetails() {
        Trip trip = createTrip();

        assertThat(trip.getRiderId()).isEqualTo(RIDER_ID);
        assertThat(trip.getStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(trip.getPickupLocation()).isEqualTo(PICKUP_LOCATION);
        assertThat(trip.getDropoffLocation()).isEqualTo(DROPOFF_LOCATION);
        assertThat(trip.getDriverId()).isNull();
    }

    @Test
    @DisplayName("Should assign a driver, set trip status to ASSIGNED, and set assignedAt")
    void assign_requestedTrip_setsDriverAndAssignedStatusAndAssignedAt() {
        Trip trip = createTrip();

        trip.assign(DRIVER_ID);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.ASSIGNED);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
        assertThat(trip.getAssignedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should reject a null driver id")
    void assign_requestedTrip_rejectsNullDriverId() {
        Trip trip = createTrip();

        assertThatThrownBy(() -> trip.assign(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("driverId must not be null");

        assertThat(trip.getStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(trip.getDriverId()).isNull();
        assertThat(trip.getAssignedAt()).isNull();
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "REQUESTED" })
    @DisplayName("Should reject driver assignment when trip is not REQUESTED")
    void assign_nonRequestedTrip_rejectsAssignment(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        UUID originalDriverId = trip.getDriverId();
        Instant originalAssignedAt = trip.getAssignedAt();

        assertThatThrownBy(() -> trip.assign(ANOTHER_DRIVER_ID)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
        assertThat(trip.getDriverId()).isEqualTo(originalDriverId);
        assertThat(trip.getAssignedAt()).isEqualTo(originalAssignedAt);
    }

    @Test
    @DisplayName("Should reject driver assignment when trip is CANCELLED with a driver already assigned")
    void assign_cancelledTripWithDriver_rejectsAssignment() {
        Trip trip = createTrip();
        trip.assign(DRIVER_ID);
        trip.cancel();
        UUID originalDriverId = trip.getDriverId();
        Instant originalAssignedAt = trip.getAssignedAt();

        assertThatThrownBy(() -> trip.assign(ANOTHER_DRIVER_ID)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(trip.getDriverId()).isEqualTo(originalDriverId);
        assertThat(trip.getAssignedAt()).isEqualTo(originalAssignedAt);
    }

    @Test
    @DisplayName("Should start an ASSIGNED trip and record the start time")
    void start_assignedTrip_setsInProgressStatusAndStartedAt() {
        Trip trip = createTrip();
        moveTripToStatus(trip, TripStatus.ASSIGNED);

        trip.start();

        assertThat(trip.getStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(trip.getStartedAt()).isNotNull();
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "ASSIGNED" })
    @DisplayName("Should reject starting a trip that is not ASSIGNED")
    void start_nonAssignedTrip_rejectsTransition(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        Instant originalStartedAt = trip.getStartedAt();

        assertThatThrownBy(trip::start).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
        assertThat(trip.getStartedAt()).isEqualTo(originalStartedAt);
    }

    @Test
    @DisplayName("Should complete an IN_PROGRESS trip and record the completion time")
    void complete_inProgressTrip_setsCompletedStatusAndCompletedAt() {
        Trip trip = createTrip();
        moveTripToStatus(trip, TripStatus.IN_PROGRESS);

        trip.complete();

        assertThat(trip.getStatus()).isEqualTo(TripStatus.COMPLETED);
        assertThat(trip.getCompletedAt()).isNotNull();
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "IN_PROGRESS" })
    @DisplayName("Should reject completing a trip that is not IN_PROGRESS")
    void complete_nonInProgressTrip_rejectsTransition(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        Instant originalCompletedAt = trip.getCompletedAt();

        assertThatThrownBy(trip::complete).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
        assertThat(trip.getCompletedAt()).isEqualTo(originalCompletedAt);
    }

    @ParameterizedTest
    @EnumSource(names = { "REQUESTED", "ASSIGNED" })
    @DisplayName("Should cancel a REQUESTED or ASSIGNED trip and record the cancellation time")
    void cancel_cancellableTrip_setsCancelledStatusAndCancelledAt(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        UUID originalDriverId = trip.getDriverId();

        trip.cancel();

        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(trip.getCancelledAt()).isNotNull();
        assertThat(trip.getDriverId()).isEqualTo(originalDriverId);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "REQUESTED", "ASSIGNED" })
    @DisplayName("Should reject cancelling a trip that is not REQUESTED or ASSIGNED")
    void cancel_nonCancellableTrip_rejectsTransition(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        Instant originalCancelledAt = trip.getCancelledAt();

        assertThatThrownBy(trip::cancel).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
        assertThat(trip.getCancelledAt()).isEqualTo(originalCancelledAt);
    }

    @Test
    @DisplayName("Should expire the search of a REQUESTED trip and record the expiry time")
    void expireSearch_requestedTrip_setsNoDriversAvailableStatusAndSearchExpiredAt() {
        Trip trip = createTrip();

        trip.expireSearch();

        assertThat(trip.getStatus()).isEqualTo(TripStatus.NO_DRIVERS_AVAILABLE);
        assertThat(trip.getSearchExpiredAt()).isNotNull();
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "REQUESTED" })
    @DisplayName("Should reject expiring the search of a trip that is not REQUESTED")
    void expireSearch_nonRequestedTrip_rejectsTransition(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        Instant originalSearchExpiredAt = trip.getSearchExpiredAt();

        assertThatThrownBy(trip::expireSearch).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
        assertThat(trip.getSearchExpiredAt()).isEqualTo(originalSearchExpiredAt);
    }

    private void moveTripToStatus(Trip trip, TripStatus status) {
        switch (status) {
            case REQUESTED -> {
                // A newly created trip is already REQUESTED.
            }
            case ASSIGNED -> trip.assign(DRIVER_ID);
            case IN_PROGRESS -> {
                trip.assign(DRIVER_ID);
                trip.start();
            }
            case COMPLETED -> {
                trip.assign(DRIVER_ID);
                trip.start();
                trip.complete();
            }
            case CANCELLED -> trip.cancel();
            case NO_DRIVERS_AVAILABLE -> trip.expireSearch();
        }
    }
}
