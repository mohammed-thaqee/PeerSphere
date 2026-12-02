package com.peersphere.community.community;

import com.peersphere.community.common.CurrentUser;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.community.CommunityDtos.CommunityDetail;
import com.peersphere.community.community.CommunityDtos.CommunitySummary;
import com.peersphere.community.community.CommunityDtos.CreateCommunityRequest;
import com.peersphere.community.community.CommunityDtos.MemberResponse;
import com.peersphere.community.community.CommunityDtos.RoleRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/communities")
public class CommunityController {

    private final CommunityService service;

    public CommunityController(CommunityService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommunityDetail create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCommunityRequest request) {
        return service.create(CurrentUser.from(jwt).id(), request);
    }

    @GetMapping
    public PageResponse<CommunitySummary> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "q", required = false) String text,
            @RequestParam(name = "category", required = false) String category,
            @RequestParam(name = "mine", defaultValue = "false") boolean mine,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.search(CurrentUser.from(jwt).id(), text, category, mine, Math.max(page, 0));
    }

    @GetMapping("/{id}")
    public CommunityDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.get(CurrentUser.from(jwt).id(), id);
    }

    @PutMapping("/{id}/membership")
    public CommunityDetail join(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.join(CurrentUser.from(jwt).id(), id);
    }

    @DeleteMapping("/{id}/membership")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.leave(CurrentUser.from(jwt).id(), id);
    }

    @GetMapping("/{id}/members")
    public PageResponse<MemberResponse> members(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                                @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.members(CurrentUser.from(jwt).id(), id, Math.max(page, 0));
    }

    @PutMapping("/{id}/members/{userId}/role")
    public MemberResponse setRole(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                  @PathVariable("userId") UUID userId, @Valid @RequestBody RoleRequest request) {
        return service.setRole(CurrentUser.from(jwt).id(), id, userId, request.role());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                             @PathVariable("userId") UUID userId) {
        service.removeMember(CurrentUser.from(jwt).id(), id, userId);
    }
}
