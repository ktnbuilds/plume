package com.librasmart.plume.trip.service;

import com.librasmart.plume.trip.dto.TripRequestDto;
import com.librasmart.plume.trip.entity.EventType;
import com.librasmart.plume.trip.entity.OutboxEvent;
import com.librasmart.plume.trip.entity.Trip;
import com.librasmart.plume.trip.entity.TripStatus;
import com.librasmart.plume.trip.event.TripCancelled;
import com.librasmart.plume.trip.event.TripRequested;
import com.librasmart.plume.trip.exception.InvalidTripStatusTransitionException;
import com.librasmart.plume.trip.exception.TripNotFoundException;
import com.librasmart.plume.trip.repository.OutboxEventRepository;
import com.librasmart.plume.trip.repository.TripRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Optional;

import static com.librasmart.plume.trip.util.TripTestData.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    @Mock
    private TripRepository tripRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private TripService tripService;

    @Test
    @DisplayName("Should save a trip and an outbox event when the request is valid")
    void createTrip_validRequest_savesTripAndOutboxEvent() {
        TripRequestDto tripRequestDto = createTripRequestDto();
        ObjectNode payload = JsonNodeFactory.instance.objectNode();

        stubTripSaveWithIdAndTimestamps();
        when(objectMapper.<ObjectNode>valueToTree(any(TripRequested.class))).thenReturn(payload);

        Trip result = tripService.createTrip(tripRequestDto);

        // Verify that the returned trip contains the expected data
        assertThat(result.getId()).isEqualTo(TRIP_ID);
        assertThat(result.getRiderId()).isEqualTo(RIDER_ID);
        assertThat(result.getPickupLocation()).isEqualTo(PICKUP_LOCATION);
        assertThat(result.getDropoffLocation()).isEqualTo(DROPOFF_LOCATION);
        assertThat(result.getStatus()).isEqualTo(TripStatus.REQUESTED);
        assertThat(result.getRequestedAt()).isNotNull();

        // Verify that the TripRequested event contains the correct trip details
        ArgumentCaptor<TripRequested> eventCaptor = ArgumentCaptor.forClass(TripRequested.class);
        verify(objectMapper).valueToTree(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isEqualTo(
                new TripRequested(TRIP_ID, RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION, result.getRequestedAt())
        );

        // Verify that the outbox event contains the expected data and is initially unpublished
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent outboxEvent = outboxCaptor.getValue();
        assertThat(outboxEvent.getTripId()).isEqualTo(TRIP_ID);
        assertThat(outboxEvent.getEventType()).isEqualTo(EventType.TRIP_REQUESTED);
        assertThat(outboxEvent.getPayload()).isSameAs(payload);
        assertThat(outboxEvent.getPublishedAt()).isNull();

        // Verify that the trip is saved before the outbox event
        InOrder inOrder = inOrder(tripRepository, outboxEventRepository);
        inOrder.verify(tripRepository).save(any(Trip.class));
        inOrder.verify(outboxEventRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("Should not save an outbox event when saving the trip fails")
    void createTrip_tripSaveFails_doesNotSaveOutboxEvent() {
        TripRequestDto tripRequestDto = createTripRequestDto();
        RuntimeException exception = new RuntimeException("Database error");

        when(tripRepository.save(any(Trip.class))).thenThrow(exception);

        assertThatThrownBy(() -> tripService.createTrip(tripRequestDto)).isSameAs(exception);

        verify(tripRepository).save(any(Trip.class));
        verifyNoInteractions(objectMapper, outboxEventRepository);
    }

    @Test
    @DisplayName("Should propagate the exception when saving the outbox event fails")
    void createTrip_outboxSaveFails_throwsException() {
        TripRequestDto tripRequestDto = createTripRequestDto();
        ObjectNode payload = JsonNodeFactory.instance.objectNode();
        RuntimeException exception = new RuntimeException("Database error");

        stubTripSaveWithIdAndTimestamps();
        when(objectMapper.<ObjectNode>valueToTree(any(TripRequested.class))).thenReturn(payload);
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenThrow(exception);

        assertThatThrownBy(() -> tripService.createTrip(tripRequestDto)).isSameAs(exception);
        verify(tripRepository).save(any(Trip.class));
        verify(objectMapper).valueToTree(any(TripRequested.class));
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    @DisplayName("Should return a trip when it exists")
    void getTrip_tripExists_returnsTrip() {
        Trip trip = createTrip();
        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));

        Trip result = tripService.getTrip(TRIP_ID);

        assertThat(result).isSameAs(trip);
        verify(tripRepository).findById(TRIP_ID);
    }

    @Test
    @DisplayName("Should throw TripNotFoundException when the trip does not exist")
    void getTrip_tripDoesNotExist_throwsTripNotFoundException() {
        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tripService.getTrip(TRIP_ID)).isInstanceOf(TripNotFoundException.class);
        verify(tripRepository).findById(TRIP_ID);
    }

    @Test
    @DisplayName("Should return the requested page of trips")
    void listTrips_validPageable_returnsPageOfTrips() {
        Pageable pageable = PageRequest.of(1, 2, Sort.by("requestedAt").descending());
        Trip trip = createTrip();
        Page<Trip> page = new PageImpl<>(List.of(trip), pageable, 3);

        when(tripRepository.findAll(pageable)).thenReturn(page);

        Page<Trip> result = tripService.listTrips(pageable);

        assertThat(result).isSameAs(page);
        verify(tripRepository).findAll(pageable);
    }

    @Test
    @DisplayName("Should cancel a trip and save an outbox event when the trip exists")
    void cancelTrip_tripExists_cancelsTripAndSavesOutboxEvent() {
        Trip trip = createTrip();
        ReflectionTestUtils.setField(trip, "id", TRIP_ID);
        trip.assign(DRIVER_ID);
        ObjectNode payload = JsonNodeFactory.instance.objectNode();

        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));
        when(objectMapper.<ObjectNode>valueToTree(any(TripCancelled.class))).thenReturn(payload);

        tripService.cancelTrip(TRIP_ID);

        verify(tripRepository).findById(TRIP_ID);
        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(trip.getCancelledAt()).isNotNull();

        // Verify that the TripCancelled event contains the correct trip details
        ArgumentCaptor<TripCancelled> eventCaptor = ArgumentCaptor.forClass(TripCancelled.class);
        verify(objectMapper).valueToTree(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isEqualTo(
                new TripCancelled(TRIP_ID, RIDER_ID, DRIVER_ID, trip.getCancelledAt())
        );

        // Verify that the outbox event contains the expected data and is initially unpublished
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent outboxEvent = outboxCaptor.getValue();
        assertThat(outboxEvent.getTripId()).isEqualTo(TRIP_ID);
        assertThat(outboxEvent.getEventType()).isEqualTo(EventType.TRIP_CANCELLED);
        assertThat(outboxEvent.getPayload()).isSameAs(payload);
        assertThat(outboxEvent.getPublishedAt()).isNull();

        // Verify that the trip is saved before the outbox event
        InOrder inOrder = inOrder(tripRepository, outboxEventRepository);
        inOrder.verify(tripRepository).save(trip);
        inOrder.verify(outboxEventRepository).save(outboxEvent);
    }

    @Test
    @DisplayName("Should not save an outbox event when saving the cancelled trip fails")
    void cancelTrip_tripSaveFails_doesNotSaveOutboxEvent() {
        Trip trip = createTrip();
        ReflectionTestUtils.setField(trip, "id", TRIP_ID);
        RuntimeException exception = new RuntimeException("Database error");

        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));
        when(tripRepository.save(trip)).thenThrow(exception);

        assertThatThrownBy(() -> tripService.cancelTrip(TRIP_ID)).isSameAs(exception);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        assertThat(trip.getCancelledAt()).isNotNull();
        verify(tripRepository).save(trip);
        verifyNoInteractions(objectMapper, outboxEventRepository);
    }

    @Test
    @DisplayName("Should throw InvalidTripStatusTransitionException when the trip cannot be cancelled")
    void cancelTrip_tripNotCancellable_throwsInvalidTripStatusTransitionException() {
        Trip trip = createTrip();
        ReflectionTestUtils.setField(trip, "id", TRIP_ID);
        trip.assign(DRIVER_ID);
        trip.start();

        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));

        assertThatThrownBy(() -> tripService.cancelTrip(TRIP_ID))
                .isInstanceOf(InvalidTripStatusTransitionException.class);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.IN_PROGRESS);
        assertThat(trip.getStartedAt()).isNotNull();
        verify(tripRepository, never()).save(trip);
        verifyNoInteractions(objectMapper, outboxEventRepository);
    }

    @Test
    @DisplayName("Should throw TripNotFoundException when the trip does not exist")
    void cancelTrip_tripDoesNotExist_throwsTripNotFoundException() {
        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tripService.cancelTrip(TRIP_ID)).isInstanceOf(TripNotFoundException.class);

        verify(tripRepository).findById(TRIP_ID);
        verify(tripRepository, never()).save(any(Trip.class));
        verifyNoInteractions(objectMapper, outboxEventRepository);
    }

    private void stubTripSaveWithIdAndTimestamps() {
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> {
            Trip trip = invocation.getArgument(0);
            ReflectionTestUtils.setField(trip, "id", TRIP_ID);
            trip.onCreate();
            return trip;
        });
    }
}
