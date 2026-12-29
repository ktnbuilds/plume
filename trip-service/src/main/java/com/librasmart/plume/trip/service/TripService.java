package com.librasmart.plume.trip.service;

import com.librasmart.plume.trip.dto.TripRequestDto;
import com.librasmart.plume.trip.entity.OutboxEvent;
import com.librasmart.plume.trip.entity.Trip;
import com.librasmart.plume.trip.event.TripCancelled;
import com.librasmart.plume.trip.event.TripEvent;
import com.librasmart.plume.trip.event.TripRequested;
import com.librasmart.plume.trip.exception.TripNotFoundException;
import com.librasmart.plume.trip.repository.OutboxEventRepository;
import com.librasmart.plume.trip.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TripService {

    private final TripRepository tripRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public Trip createTrip(TripRequestDto tripRequestDto) {
        Trip trip = new Trip(
                tripRequestDto.riderId(),
                tripRequestDto.pickupLocation(),
                tripRequestDto.dropoffLocation()
        );

        Trip savedTrip = tripRepository.save(trip);

        TripRequested event = new TripRequested(
                savedTrip.getId(),
                savedTrip.getRiderId(),
                savedTrip.getPickupLocation(),
                savedTrip.getDropoffLocation(),
                savedTrip.getRequestedAt()
        );

        saveToOutbox(event);

        return savedTrip;
    }

    public Trip getTrip(UUID tripId) {
        return tripRepository.findById(tripId).orElseThrow(() -> new TripNotFoundException(tripId));
    }

    public Page<Trip> listTrips(Pageable pageable) {
        return tripRepository.findAll(pageable);
    }

    @Transactional
    public void cancelTrip(UUID tripId) {
        Trip trip = getTrip(tripId);
        trip.cancel();

        tripRepository.save(trip);

        TripCancelled event = new TripCancelled(
                trip.getId(),
                trip.getRiderId(),
                trip.getDriverId(),
                trip.getCancelledAt()
        );

        saveToOutbox(event);
    }

    private void saveToOutbox(TripEvent event) {
        ObjectNode payload = objectMapper.valueToTree(event);
        outboxEventRepository.save(new OutboxEvent(event.tripId(), event.eventType(), payload));
    }
}
