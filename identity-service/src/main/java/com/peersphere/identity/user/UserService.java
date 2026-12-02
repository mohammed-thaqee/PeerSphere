package com.peersphere.identity.user;

import com.peersphere.identity.common.ApiException;
import com.peersphere.identity.common.Passwords;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UserResponse me(UUID id) {
        return UserResponse.from(requireActive(id));
    }

    public UserResponse updateProfile(UUID id, ProfileUpdateRequest request) {
        User user = requireActive(id);
        user.updateProfile(request);
        return UserResponse.from(user);
    }

    public void changePassword(UUID id, ChangePasswordRequest request) {
        User user = requireActive(id);
        if (!Passwords.fitsBcrypt(request.currentPassword())
                || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
    }

    @Transactional(readOnly = true)
    public PublicProfileResponse publicProfile(UUID requesterId, UUID id) {
        requireActive(requesterId);
        return users.findById(id)
                .filter(u -> u.getStatus() == AccountStatus.ACTIVE)
                .map(PublicProfileResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    /** Active members who are willing to mentor, excluding the caller. Skill must match exactly. */
    @Transactional(readOnly = true)
    public List<PublicProfileResponse> findMentors(UUID requesterId, String text, String department,
                                                   String skill, int page) {
        requireActive(requesterId);
        Specification<User> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("status"), AccountStatus.ACTIVE));
            where.add(cb.isTrue(root.get("willingToMentor")));
            where.add(cb.notEqual(root.get("id"), requesterId));
            if (department != null && !department.isBlank()) {
                where.add(cb.equal(cb.lower(root.get("department")), department.strip().toLowerCase(Locale.ROOT)));
            }
            if (skill != null && !skill.isBlank()) {
                where.add(cb.isMember(skill.strip(), root.<java.util.Set<String>>get("skills")));
            }
            if (text != null && !text.isBlank()) {
                // Escape LIKE wildcards so the search text is matched literally.
                String escaped = text.strip().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern, '\\'),
                        cb.like(cb.lower(root.get("currentOrganization")), pattern, '\\'),
                        cb.like(cb.lower(root.get("professionalDomain")), pattern, '\\')));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        return users.findAll(filter, PageRequest.of(page, 20, Sort.by("fullName")))
                .map(PublicProfileResponse::from).getContent();
    }

    /** A token can outlive a suspension, so the current status is checked in the database. */
    private User requireActive(UUID id) {
        return users.findById(id)
                .filter(u -> u.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Account is not active"));
    }
}
