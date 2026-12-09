package com.librasmart.plume.trip.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.UUID;

// TODO: Replace regular index with a partial index targeting only unpublished outbox events.
@Entity
@Table(
        name = "outbox_events",
        indexes = @Index(name = "idx_outbox_published_at", columnList = "published_at")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent {

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID tripId;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private EventType eventType;

    @Column(nullable = false)
    @JdbcTypeCode(SqlTypes.JSON)
    private ObjectNode payload;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant publishedAt;

    public OutboxEvent(UUID tripId, EventType eventType, ObjectNode payload) {
        this.tripId = tripId;
        this.eventType = eventType;
        this.payload = payload;
    }

    @PrePersist
    public void onCreate() { this.createdAt = Instant.now(); }

    public void markAsPublished() { this.publishedAt = Instant.now(); }
}