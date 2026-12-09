package com.librasmart.plume.matching.event;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        property = "eventType",
        visible = true,
        defaultImpl = UnknownTripEvent.class
)
@JsonSubTypes({
        @JsonSubTypes.Type(value = TripRequested.class, name = "TRIP_REQUESTED"),
})
public sealed interface TripEvent permits TripRequested, UnknownTripEvent { }
