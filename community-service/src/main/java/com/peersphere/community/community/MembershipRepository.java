package com.peersphere.community.community;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    Optional<Membership> findByCommunityIdAndUserId(UUID communityId, UUID userId);

    Page<Membership> findByCommunityId(UUID communityId, Pageable pageable);
}
