package com.librasmart.plume.trip.exception;

import java.util.UUID;

public class EventNotFoundException extends RuntimeException {
    public EventNotFoundException(UUID eventId) {
        super("Outbox event not found with ID: " + eventId);
    }
}
