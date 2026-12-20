package com.librasmart.plume.trip.service;

import com.librasmart.plume.trip.dto.TripRequestDto;
import com.librasmart.plume.trip.entity.EventType;
import com.librasmart.plume.trip.entity.Location;
import com.librasmart.plume.trip.entity.OutboxEvent;
import com.librasmart.plume.trip.entity.Trip;
import com.librasmart.plume.trip.entity.TripStatus;
import com.librasmart.plume.trip.event.TripRequested;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    private static final UUID TRIP_ID = UUID.fromString("7f3a9c21-6d84-4e52-a1b7-93c5d8e20f46");
    private static final UUID RIDER_ID = UUID.fromString("8cb305d9-b23a-4ad1-9ca2-5c0e9c9e0076");
    private static final Location PICKUP_LOCATION = new Location(6.5244, 3.3792);
    private static final Location DROPOFF_LOCATION = new Location(6.4550, 3.3941);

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
        TripRequestDto tripRequestDto = new TripRequestDto(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
        ObjectNode payload = JsonNodeFactory.instance.objectNode();

        stubTripSaveWithIdAndTimestamps();
        when(objectMapper.<ObjectNode>valueToTree(any(TripRequested.class))).thenReturn(payload);

        Trip result = tripService.createTrip(tripRequestDto);

        // The returned trip is the saved one, built from the request
        assertThat(result.getId()).isEqualTo(TRIP_ID);
        assertThat(result.getRiderId()).isEqualTo(RIDER_ID);
        assertThat(result.getPickupLocation()).isEqualTo(PICKUP_LOCATION);
        assertThat(result.getDropoffLocation()).isEqualTo(DROPOFF_LOCATION);
        assertThat(result.getStatus()).isEqualTo(TripStatus.REQUESTED);

        // The domain event is built from the saved trip (with its generated id and timestamp)
        ArgumentCaptor<TripRequested> eventCaptor = ArgumentCaptor.forClass(TripRequested.class);
        verify(objectMapper).valueToTree(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isEqualTo(new TripRequested(
                TRIP_ID, RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION, result.getRequestedAt()));

        // The outbox row carries the trip id, event type and serialized payload
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent outboxEvent = outboxCaptor.getValue();
        assertThat(outboxEvent.getTripId()).isEqualTo(TRIP_ID);
        assertThat(outboxEvent.getEventType()).isEqualTo(EventType.TRIP_REQUESTED);
        assertThat(outboxEvent.getPayload()).isSameAs(payload);
        assertThat(outboxEvent.getPublishedAt()).isNull();

        // The trip is saved before the outbox event, so the event can reference its id
        InOrder inOrder = inOrder(tripRepository, outboxEventRepository);
        inOrder.verify(tripRepository).save(any(Trip.class));
        inOrder.verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    @DisplayName("Should not save an outbox event when saving the trip fails")
    void createTrip_tripSaveFails_doesNotSaveOutboxEvent() {
        TripRequestDto tripRequestDto = new TripRequestDto(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
        RuntimeException exception = new RuntimeException("Database error");

        when(tripRepository.save(any(Trip.class))).thenThrow(exception);

        assertThatThrownBy(() -> tripService.createTrip(tripRequestDto)).isSameAs(exception);

        verify(tripRepository).save(any(Trip.class));
        verifyNoInteractions(objectMapper, outboxEventRepository);
    }

    @Test
    @DisplayName("Should propagate the exception when saving the outbox event fails")
    void createTrip_outboxSaveFails_throwsException() {
        TripRequestDto tripRequestDto = new TripRequestDto(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
        ObjectNode payload = JsonNodeFactory.instance.objectNode();
        RuntimeException exception = new RuntimeException("Database error");

        stubTripSaveWithIdAndTimestamps();
        when(objectMapper.<ObjectNode>valueToTree(any(TripRequested.class))).thenReturn(payload);
        when(outboxEventRepository.save(any(OutboxEvent.class))).thenThrow(exception);

        assertThatThrownBy(() -> tripService.createTrip(tripRequestDto)).isSameAs(exception);
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }

    @Test
    @DisplayName("Should return a trip when it exists")
    void getTrip_tripExists_returnsTrip() {
        Trip trip = new Trip(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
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
        Trip trip = new Trip(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
        Page<Trip> page = new PageImpl<>(List.of(trip), pageable, 3);

        when(tripRepository.findAll(pageable)).thenReturn(page);

        Page<Trip> result = tripService.listTrips(pageable);

        assertThat(result).isSameAs(page);
        verify(tripRepository).findAll(pageable);
    }

    @Test
    @DisplayName("Should cancel a trip when it exists")
    void cancelTrip_tripExists_cancelsTrip() {
        Trip trip = new Trip(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.of(trip));

        tripService.cancelTrip(TRIP_ID);

        assertThat(trip.getStatus()).isEqualTo(TripStatus.CANCELLED);
        verify(tripRepository).findById(TRIP_ID);
    }

    @Test
    @DisplayName("Should throw TripNotFoundException when the trip does not exist")
    void cancelTrip_tripDoesNotExist_throwsTripNotFoundException() {
        when(tripRepository.findById(TRIP_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tripService.cancelTrip(TRIP_ID)).isInstanceOf(TripNotFoundException.class);
        verify(tripRepository).findById(TRIP_ID);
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
