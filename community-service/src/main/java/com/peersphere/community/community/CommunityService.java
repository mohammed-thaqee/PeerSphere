package com.peersphere.community.community;

import com.peersphere.community.common.ApiException;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.community.CommunityDtos.CommunityDetail;
import com.peersphere.community.community.CommunityDtos.CommunitySummary;
import com.peersphere.community.community.CommunityDtos.CreateCommunityRequest;
import com.peersphere.community.community.CommunityDtos.MemberResponse;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class CommunityService {

    private final CommunityRepository communities;
    private final MembershipRepository memberships;
    private final MembershipGuard guard;
    private final Clock clock;

    public CommunityService(CommunityRepository communities, MembershipRepository memberships,
                            MembershipGuard guard, Clock clock) {
        this.communities = communities;
        this.memberships = memberships;
        this.guard = guard;
        this.clock = clock;
    }

    public CommunityDetail create(UUID userId, CreateCommunityRequest request) {
        String name = request.name().strip();
        if (communities.existsByNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "A community with this name already exists");
        }
        Community community = new Community(name, request.description(), blankToNull(request.category()),
                userId, clock.instant());
        community.memberJoined();
        communities.saveAndFlush(community);
        memberships.save(new Membership(community.getId(), userId, MemberRole.OWNER, clock.instant()));
        return detail(community, MemberRole.OWNER);
    }

    @Transactional(readOnly = true)
    public PageResponse<CommunitySummary> search(UUID userId, String text, String category, boolean mine, int page) {
        Specification<Community> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (StringUtils.hasText(text)) {
                // Escape LIKE wildcards so the search text is matched literally.
                String escaped = text.strip().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("description")), pattern, '\\')));
            }
            if (StringUtils.hasText(category)) {
                where.add(cb.equal(cb.lower(root.get("category")), category.strip().toLowerCase(Locale.ROOT)));
            }
            if (mine) {
                Subquery<UUID> joined = query.subquery(UUID.class);
                Root<Membership> membership = joined.from(Membership.class);
                joined.select(membership.get("communityId")).where(cb.equal(membership.get("userId"), userId));
                where.add(root.get("id").in(joined));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by("name"));
        return PageResponse.of(communities.findAll(filter, request), CommunitySummary::from);
    }

    @Transactional(readOnly = true)
    public CommunityDetail get(UUID userId, UUID communityId) {
        Community community = communities.findById(communityId).orElseThrow(CommunityService::notFound);
        MemberRole role = memberships.findByCommunityIdAndUserId(communityId, userId)
                .map(Membership::getRole).orElse(null);
        return detail(community, role);
    }

    /** Safe to repeat: joining twice adds one membership. */
    public CommunityDetail join(UUID userId, UUID communityId) {
        Community community = communities.findByIdForUpdate(communityId).orElseThrow(CommunityService::notFound);
        MemberRole role = memberships.findByCommunityIdAndUserId(communityId, userId)
                .map(Membership::getRole).orElse(null);
        if (role == null) {
            memberships.save(new Membership(communityId, userId, MemberRole.MEMBER, clock.instant()));
            community.memberJoined();
            role = MemberRole.MEMBER;
        }
        return detail(community, role);
    }

    public void leave(UUID userId, UUID communityId) {
        Community community = communities.findByIdForUpdate(communityId).orElseThrow(CommunityService::notFound);
        memberships.findByCommunityIdAndUserId(communityId, userId).ifPresent(membership -> {
            if (membership.getRole() == MemberRole.OWNER) {
                throw new ApiException(HttpStatus.CONFLICT, "The owner cannot leave their own community");
            }
            memberships.delete(membership);
            community.memberLeft();
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<MemberResponse> members(UUID userId, UUID communityId, int page) {
        guard.requireMember(communityId, userId);
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by("joinedAt"));
        return PageResponse.of(memberships.findByCommunityId(communityId, request), MemberResponse::from);
    }

    /** Owner only. Promotes a member to moderator or demotes one. */
    public MemberResponse setRole(UUID actorId, UUID communityId, UUID targetId, MemberRole role) {
        communities.findByIdForUpdate(communityId).orElseThrow(CommunityService::notFound);
        if (guard.requireMember(communityId, actorId).getRole() != MemberRole.OWNER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the owner can change roles");
        }
        if (role == MemberRole.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ownership cannot be assigned");
        }
        if (actorId.equals(targetId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The owner's role cannot be changed");
        }
        Membership target = memberships.findByCommunityIdAndUserId(communityId, targetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That user is not a member"));
        target.setRole(role);
        return MemberResponse.from(target);
    }

    /** The owner can remove anyone else; a moderator can remove ordinary members. */
    public void removeMember(UUID actorId, UUID communityId, UUID targetId) {
        Community community = communities.findByIdForUpdate(communityId).orElseThrow(CommunityService::notFound);
        Membership actor = guard.requireStaff(communityId, actorId);
        if (actorId.equals(targetId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use leave to remove yourself");
        }
        Membership target = memberships.findByCommunityIdAndUserId(communityId, targetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That user is not a member"));
        boolean allowed = actor.getRole() == MemberRole.OWNER || target.getRole() == MemberRole.MEMBER;
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot remove a moderator or the owner");
        }
        memberships.delete(target);
        community.memberLeft();
    }

    private static CommunityDetail detail(Community c, MemberRole myRole) {
        return new CommunityDetail(CommunitySummary.from(c), c.getDescription(), c.getCreatedAt(), myRole);
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Community not found");
    }
}
