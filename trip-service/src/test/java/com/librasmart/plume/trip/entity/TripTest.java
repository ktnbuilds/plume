package com.librasmart.plume.trip.entity;

import com.librasmart.plume.trip.exception.InvalidTripStatusTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Stream;

import static com.librasmart.plume.trip.util.TripTestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripTest {

    @Test
    @DisplayName("Should have REQUESTED status and no driver when created")
    void constructor_newTrip_hasRequestedStatusAndNoDriver() {
        Trip trip = createTrip();

        assertThat(trip.getStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(trip.getDriverId()).isNull();
    }

    @ParameterizedTest
    @EnumSource
    @DisplayName("Should reject null status")
    void transitionTo_anyTrip_rejectsNullStatus(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);

        assertThatThrownBy(() -> trip.transitionTo(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("next status must not be null");

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
    }

    @ParameterizedTest
    @EnumSource
    @DisplayName("Should reject transitions to ASSIGNED through transitionTo")
    void transitionTo_anyTrip_rejectsTransitionToAssigned(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);

        assertThatThrownBy(() -> trip.transitionTo(TripStatus.ASSIGNED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Use assign(driverId) to move a trip to ASSIGNED");

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "ASSIGNED" })
    @DisplayName("Should reject transitions to the same status")
    void transitionTo_anyTrip_rejectsTransitionToSameStatus(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);

        assertThatThrownBy(() -> trip.transitionTo(currentStatus)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
    }

    @ParameterizedTest
    @EnumSource(names = { "CANCELLED", "NO_DRIVERS_AVAILABLE" })
    @DisplayName("Should transition from REQUESTED to an allowed status")
    void transitionTo_requestedTrip_transitionsToAllowedStatus(TripStatus nextStatus) {
        Trip trip = createTrip();

        trip.transitionTo(nextStatus);

        assertThat(trip.getStatus()).isEqualTo(nextStatus);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "ASSIGNED", "CANCELLED", "NO_DRIVERS_AVAILABLE" })
    @DisplayName("Should reject invalid transitions from REQUESTED")
    void transitionTo_requestedTrip_rejectsInvalidTransition(TripStatus nextStatus) {
        Trip trip = createTrip();

        assertThatThrownBy(() -> trip.transitionTo(nextStatus)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.REQUESTED);
    }

    @ParameterizedTest
    @EnumSource(names = { "IN_PROGRESS", "CANCELLED" })
    @DisplayName("Should transition from ASSIGNED to an allowed status")
    void transitionTo_assignedTrip_transitionsToAllowedStatus(TripStatus nextStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, TripStatus.ASSIGNED);

        trip.transitionTo(nextStatus);

        assertThat(trip.getStatus()).isEqualTo(nextStatus);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "ASSIGNED", "IN_PROGRESS", "CANCELLED" })
    @DisplayName("Should reject invalid transitions from ASSIGNED")
    void transitionTo_assignedTrip_rejectsInvalidTransition(TripStatus nextStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, TripStatus.ASSIGNED);

        assertThatThrownBy(() -> trip.transitionTo(nextStatus)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.ASSIGNED);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @Test
    @DisplayName("Should transition from IN_PROGRESS to COMPLETED")
    void transitionTo_inProgressTrip_transitionsToCompleted() {
        Trip trip = createTrip();
        moveTripToStatus(trip, TripStatus.IN_PROGRESS);

        trip.transitionTo(TripStatus.COMPLETED);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.COMPLETED);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "ASSIGNED", "COMPLETED" })
    @DisplayName("Should reject invalid transitions from IN_PROGRESS")
    void transitionTo_inProgressTrip_rejectsInvalidTransition(TripStatus nextStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, TripStatus.IN_PROGRESS);

        assertThatThrownBy(() -> trip.transitionTo(nextStatus)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
    }

    @ParameterizedTest
    @MethodSource("terminalStatusTransitions")
    @DisplayName("Should reject any transition from a terminal status")
    void transitionTo_terminalTrip_rejectsAnyTransition(TripStatus currentStatus, TripStatus nextStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);

        assertThatThrownBy(() -> trip.transitionTo(nextStatus)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
    }

    @Test
    @DisplayName("Should assign a driver and set trip status to ASSIGNED")
    void assign_requestedTrip_setsDriverAndAssignedStatus() {
        Trip trip = createTrip();

        trip.assign(DRIVER_ID);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.ASSIGNED);
        assertThat(trip.getDriverId()).isEqualTo(DRIVER_ID);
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
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = { "REQUESTED" })
    @DisplayName("Should reject driver assignment when trip is not REQUESTED")
    void assign_nonRequestedTrip_rejectsAssignment(TripStatus currentStatus) {
        Trip trip = createTrip();
        moveTripToStatus(trip, currentStatus);
        UUID originalDriverId = trip.getDriverId();

        assertThatThrownBy(() -> trip.assign(ANOTHER_DRIVER_ID)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(currentStatus);
        assertThat(trip.getDriverId()).isEqualTo(originalDriverId);
    }

    @Test
    @DisplayName("Should reject driver assignment when trip is CANCELLED with a driver already assigned")
    void assign_cancelledTripWithDriver_rejectsAssignment() {
        Trip trip = createTrip();
        trip.assign(DRIVER_ID);
        trip.transitionTo(TripStatus.CANCELLED);
        UUID originalDriverId = trip.getDriverId();

        assertThatThrownBy(() -> trip.assign(ANOTHER_DRIVER_ID)).isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(trip.getDriverId()).isEqualTo(originalDriverId);
    }

    private static Stream<Arguments> terminalStatusTransitions() {
        return Stream.of(
                TripStatus.COMPLETED,
                TripStatus.CANCELLED,
                TripStatus.NO_DRIVERS_AVAILABLE
        ).flatMap(currentStatus ->
                Arrays.stream(TripStatus.values())
                        .filter(nextStatus -> nextStatus != TripStatus.ASSIGNED)
                        .map(nextStatus -> Arguments.of(currentStatus, nextStatus))
        );
    }

    private void moveTripToStatus(Trip trip, TripStatus status) {
        switch (status) {
            case REQUESTED -> {
                // A newly created trip is already REQUESTED.
            }
            case ASSIGNED -> trip.assign(DRIVER_ID);
            case IN_PROGRESS -> {
                trip.assign(DRIVER_ID);
                trip.transitionTo(TripStatus.IN_PROGRESS);
            }
            case COMPLETED -> {
                trip.assign(DRIVER_ID);
                trip.transitionTo(TripStatus.IN_PROGRESS);
                trip.transitionTo(TripStatus.COMPLETED);
            }
            case CANCELLED -> trip.transitionTo(TripStatus.CANCELLED);
            case NO_DRIVERS_AVAILABLE -> trip.transitionTo(TripStatus.NO_DRIVERS_AVAILABLE);
        }
    }
}
