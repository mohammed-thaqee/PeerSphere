package com.peersphere.community.community;

import com.peersphere.community.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Shared membership checks, used by communities, discussions and events. */
@Component
public class MembershipGuard {

    private final MembershipRepository memberships;

    public MembershipGuard(MembershipRepository memberships) {
        this.memberships = memberships;
    }

    public Membership requireMember(UUID communityId, UUID userId) {
        return memberships.findByCommunityIdAndUserId(communityId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Join this community first"));
    }

    public Membership requireStaff(UUID communityId, UUID userId) {
        Membership membership = requireMember(communityId, userId);
        if (!membership.isStaff()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the owner or moderators can do this");
        }
        return membership;
    }
}
