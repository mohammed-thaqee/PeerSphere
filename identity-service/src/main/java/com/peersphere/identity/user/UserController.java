package com.peersphere.identity.user;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(userId(jwt));
    }

    @PutMapping("/me/profile")
    public UserResponse updateProfile(@AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody ProfileUpdateRequest request) {
        return service.updateProfile(userId(jwt), request);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody ChangePasswordRequest request) {
        service.changePassword(userId(jwt), request);
    }

    @GetMapping("/mentors")
    public List<PublicProfileResponse> mentors(@AuthenticationPrincipal Jwt jwt,
                                               @RequestParam(name = "q", required = false) String text,
                                               @RequestParam(name = "department", required = false) String department,
                                               @RequestParam(name = "skill", required = false) String skill,
                                               @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.findMentors(userId(jwt), text, department, skill, Math.max(page, 0));
    }

    @GetMapping("/{id}")
    public PublicProfileResponse publicProfile(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.publicProfile(userId(jwt), id);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
