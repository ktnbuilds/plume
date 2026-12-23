package com.librasmart.plume.trip.util;

import com.librasmart.plume.trip.dto.TripRequestDto;
import com.librasmart.plume.trip.entity.Location;
import com.librasmart.plume.trip.entity.Trip;

import java.util.UUID;

public final class TripTestData {

    public static final UUID TRIP_ID = UUID.fromString("7f3a9c21-6d84-4e52-a1b7-93c5d8e20f46");
    public static final UUID RIDER_ID = UUID.fromString("8cb305d9-b23a-4ad1-9ca2-5c0e9c9e0076");
    public static final UUID DRIVER_ID = UUID.fromString("c0438f77-c665-4c11-8c47-d0c9b18cb1ae");
    public static final UUID ANOTHER_DRIVER_ID = UUID.fromString("053892b3-33f5-43a6-805a-31569346966c");

    public static final Location PICKUP_LOCATION = new Location(6.5244, 3.3792);
    public static final Location DROPOFF_LOCATION = new Location(6.4550, 3.3941);

    private TripTestData() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    public static Trip createTrip() {
        return new Trip(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
    }

    public static TripRequestDto createTripRequestDto() {
        return new TripRequestDto(RIDER_ID, PICKUP_LOCATION, DROPOFF_LOCATION);
    }
}
