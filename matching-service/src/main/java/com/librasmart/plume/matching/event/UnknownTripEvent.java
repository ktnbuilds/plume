package com.librasmart.plume.matching.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UnknownTripEvent(UUID eventId, String eventType, UUID tripId) implements TripEvent { }
