package com.peersphere.identity.admin;

import com.peersphere.identity.user.AccountStatus;
import com.peersphere.identity.user.Role;
import com.peersphere.identity.user.UserResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    public record StatusRequest(@NotNull AccountStatus status) {
    }

    public record RolesRequest(@NotEmpty Set<@NotNull Role> roles) {
    }

    private final AdminUserService service;

    public AdminUserController(AdminUserService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserResponse> list(@AuthenticationPrincipal Jwt jwt,
                                   @RequestParam(name = "status", defaultValue = "PENDING_VERIFICATION") AccountStatus status,
                                   @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(actor(jwt), status, Math.max(page, 0));
    }

    @PutMapping("/{id}/status")
    public UserResponse setStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                  @Valid @RequestBody StatusRequest request) {
        return service.setStatus(actor(jwt), id, request.status());
    }

    @PutMapping("/{id}/roles")
    public UserResponse setRoles(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                 @Valid @RequestBody RolesRequest request) {
        return service.setRoles(actor(jwt), id, request.roles());
    }

    private static UUID actor(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
