package com.librasmart.plume.trip.service;

import com.librasmart.plume.trip.entity.OutboxEvent;
import com.librasmart.plume.trip.exception.EventNotFoundException;
import com.librasmart.plume.trip.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxEventService {

    private final OutboxEventRepository outboxEventRepository;

    @Transactional
    public void markAsPublished(UUID eventId) {
        OutboxEvent event = outboxEventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        event.markAsPublished();
    }
}
