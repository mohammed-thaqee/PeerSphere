package com.peersphere.contribution.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SummaryRepository extends JpaRepository<ContributionSummary, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ContributionSummary s where s.userId = :id")
    Optional<ContributionSummary> findByIdForUpdate(@Param("id") UUID id);

    Page<ContributionSummary> findByTotalPointsGreaterThan(int points, Pageable pageable);

    long countByTotalPointsGreaterThan(int points);
}
