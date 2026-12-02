package com.peersphere.contribution.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface LedgerRepository extends JpaRepository<LedgerEntry, UUID> {

    boolean existsByEventId(UUID eventId);

    boolean existsByEventTypeAndSourceId(String eventType, UUID sourceId);

    Page<LedgerEntry> findByUserId(UUID userId, Pageable pageable);

    @Query("""
            select count(l) from LedgerEntry l
            where l.userId = :userId and l.eventType = :type and l.points > 0
              and l.occurredAt >= :from and l.occurredAt < :to
            """)
    long countRewarded(@Param("userId") UUID userId, @Param("type") String type,
                       @Param("from") Instant from, @Param("to") Instant to);
}
