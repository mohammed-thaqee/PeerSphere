package com.peersphere.learning.classes;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ClassRepository extends JpaRepository<ClassSession, UUID>, JpaSpecificationExecutor<ClassSession> {

    /** Locks the row so that two people cannot take the last seat. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ClassSession c where c.id = :id")
    Optional<ClassSession> findByIdForUpdate(@Param("id") UUID id);
}
