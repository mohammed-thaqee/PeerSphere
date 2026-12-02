package com.peersphere.identity.admin;

import com.peersphere.identity.common.ApiException;
import com.peersphere.identity.user.AccountStatus;
import com.peersphere.identity.user.Role;
import com.peersphere.identity.user.User;
import com.peersphere.identity.user.UserRepository;
import com.peersphere.identity.user.UserResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class AdminUserService {

    private static final int PAGE_SIZE = 20;

    private final UserRepository users;

    public AdminUserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(UUID actorId, AccountStatus status, int page) {
        requireCurrentAdmin(actorId);
        return users.findByStatus(status, PageRequest.of(page, PAGE_SIZE, Sort.by("createdAt")))
                .map(UserResponse::from)
                .getContent();
    }

    public UserResponse setStatus(UUID actorId, UUID targetId, AccountStatus status) {
        User target = targetOf(actorId, targetId);
        target.setStatus(status);
        return UserResponse.from(target);
    }

    public UserResponse setRoles(UUID actorId, UUID targetId, Set<Role> roles) {
        User target = targetOf(actorId, targetId);
        target.replaceRoles(roles);
        return UserResponse.from(target);
    }

    private User targetOf(UUID actorId, UUID targetId) {
        requireCurrentAdmin(actorId);
        // Prevents an admin from locking themselves (and possibly everyone) out.
        if (actorId.equals(targetId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Admins cannot change their own status or roles");
        }
        return users.findById(targetId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    /** A token can outlive a demotion or suspension, so check the database as well. */
    private void requireCurrentAdmin(UUID actorId) {
        users.findById(actorId)
                .filter(u -> u.getStatus() == AccountStatus.ACTIVE && u.getRoles().contains(Role.ADMIN))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Administrator access required"));
    }
}
