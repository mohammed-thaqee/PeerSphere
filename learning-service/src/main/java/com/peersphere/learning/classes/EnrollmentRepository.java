package com.peersphere.learning.classes;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {

    Optional<Enrollment> findByClassIdAndUserId(UUID classId, UUID userId);

    boolean existsByClassIdAndUserId(UUID classId, UUID userId);

    List<Enrollment> findByClassIdOrderByEnrolledAtAsc(UUID classId);
}
