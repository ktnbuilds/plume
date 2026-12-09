package com.librasmart.plume.trip.repository;

import com.librasmart.plume.trip.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    Optional<OutboxEvent> findFirstByPublishedAtIsNullOrderByCreatedAtAscIdAsc();
}
