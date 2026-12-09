package com.librasmart.plume.trip.service;

import com.librasmart.plume.trip.dto.TripRequestDto;
import com.librasmart.plume.trip.entity.Trip;
import com.librasmart.plume.trip.entity.TripStatus;
import com.librasmart.plume.trip.event.TripEventProducer;
import com.librasmart.plume.trip.event.TripRequestedEvent;
import com.librasmart.plume.trip.exception.TripNotFoundException;
import com.librasmart.plume.trip.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TripService {

    private final TripRepository tripRepository;
    private final TripEventProducer tripEventProducer;

    public Trip createTrip(TripRequestDto tripRequestDto) {
        Trip trip = new Trip(
                tripRequestDto.riderId(),
                tripRequestDto.pickupLocation(),
                tripRequestDto.dropoffLocation()
        );

        Trip savedTrip = tripRepository.save(trip);

        TripRequestedEvent event = new TripRequestedEvent(
                savedTrip.getId(),
                savedTrip.getRiderId(),
                savedTrip.getPickupLocation(),
                savedTrip.getDropoffLocation(),
                savedTrip.getRequestedAt()
        );

        tripEventProducer.publishTripRequested(event);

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
        trip.transitionTo(TripStatus.CANCELLED);
    }
}
