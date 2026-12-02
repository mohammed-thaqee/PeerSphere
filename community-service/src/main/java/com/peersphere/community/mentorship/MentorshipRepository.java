package com.peersphere.community.mentorship;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface MentorshipRepository extends JpaRepository<MentorshipRequest, UUID> {

    boolean existsByMenteeIdAndMentorIdAndStatusIn(UUID menteeId, UUID mentorId,
                                                   Collection<MentorshipStatus> statuses);

    Page<MentorshipRequest> findByMentorId(UUID mentorId, Pageable pageable);

    Page<MentorshipRequest> findByMentorIdAndStatus(UUID mentorId, MentorshipStatus status, Pageable pageable);

    Page<MentorshipRequest> findByMenteeId(UUID menteeId, Pageable pageable);

    Page<MentorshipRequest> findByMenteeIdAndStatus(UUID menteeId, MentorshipStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MentorshipRequest r where r.id = :id")
    Optional<MentorshipRequest> findByIdForUpdate(@Param("id") UUID id);
}
