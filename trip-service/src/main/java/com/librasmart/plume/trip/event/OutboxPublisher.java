package com.librasmart.plume.trip.event;

import com.librasmart.plume.trip.entity.OutboxEvent;
import com.librasmart.plume.trip.repository.OutboxEventRepository;
import com.librasmart.plume.trip.service.OutboxEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ObjectNode;

import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisher {

    private static final int SEND_TIMEOUT_SECONDS = 10;

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventService outboxEventService;
    private final TripEventProducer tripEventProducer;

    @Scheduled(fixedDelayString = "${outbox.publisher.fixed-delay:1000}")
    public void publishPendingEvents() {

        while (true) {
            Optional<OutboxEvent> pendingEvent = outboxEventRepository.findFirstByPublishedAtIsNullOrderByCreatedAtAscIdAsc();

            if (pendingEvent.isEmpty()) return;
            OutboxEvent event = pendingEvent.get();

            try {
                ObjectNode message = event.getPayload().deepCopy();

                message.put("eventId", event.getId().toString());
                message.put("eventType", event.getEventType().name());
                message.put("occurredAt", event.getCreatedAt().toString());

                tripEventProducer.publish(event.getTripId().toString(), message)
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);

                outboxEventService.markAsPublished(event.getId());

                log.info("Published outbox event {} to topic {}", event.getId(), TripEventProducer.TOPIC);

            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                log.warn("Outbox publishing interrupted");
                return;

            } catch (ExecutionException | TimeoutException | CancellationException ex) {
                log.error("Failed to publish outbox event {}. It will be retried.", event.getId(), ex);
                return;

            } catch (Exception ex) {
                log.error("Error processing outbox event {}", event.getId(), ex);
                return;
            }
        }
    }
}

