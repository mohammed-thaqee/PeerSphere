package com.peersphere.contribution.volunteering;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RegistrationRepository extends JpaRepository<Registration, UUID> {

    Optional<Registration> findByOpportunityIdAndUserId(UUID opportunityId, UUID userId);

    Page<Registration> findByUserId(UUID userId, Pageable pageable);

    Page<Registration> findByOpportunityId(UUID opportunityId, Pageable pageable);

    Page<Registration> findByOpportunityIdAndStatus(UUID opportunityId, RegistrationStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Registration r where r.id = :id")
    Optional<Registration> findByIdForUpdate(@Param("id") UUID id);
}
