package com.peersphere.community.event;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    /** Oldest first, so events leave in the order they happened. */
    List<OutboxEvent> findTop20ByPublishedAtIsNullOrderByOccurredAtAsc();
}
