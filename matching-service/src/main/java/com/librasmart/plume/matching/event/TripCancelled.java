package com.librasmart.plume.matching.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TripCancelled(
        UUID eventId,
        UUID tripId
) implements TripEvent { }
