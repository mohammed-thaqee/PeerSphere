package com.peersphere.community.activity;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<CommunityEvent, UUID> {

    Page<CommunityEvent> findByCommunityId(UUID communityId, Pageable pageable);

    Page<CommunityEvent> findByCommunityIdAndStatus(UUID communityId, EventStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CommunityEvent e where e.id = :id")
    Optional<CommunityEvent> findByIdForUpdate(@Param("id") UUID id);
}
