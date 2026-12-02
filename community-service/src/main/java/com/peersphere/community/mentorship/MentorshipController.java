package com.peersphere.community.mentorship;

import com.peersphere.community.common.CurrentUser;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.mentorship.MentorshipDtos.CreateRequest;
import com.peersphere.community.mentorship.MentorshipDtos.RequestResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/mentorship/requests")
public class MentorshipController {

    private final MentorshipService service;

    public MentorshipController(MentorshipService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse request(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRequest request) {
        return service.request(CurrentUser.from(jwt).id(), jwt.getTokenValue(), request);
    }

    @GetMapping
    public PageResponse<RequestResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "view", defaultValue = "INCOMING") MentorshipView view,
            @RequestParam(name = "status", required = false) MentorshipStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(CurrentUser.from(jwt).id(), view, status, Math.max(page, 0));
    }

    @PostMapping("/{id}/accept")
    public RequestResponse accept(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.accept(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/{id}/decline")
    public RequestResponse decline(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.decline(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/{id}/cancel")
    public RequestResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.cancel(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/{id}/complete")
    public RequestResponse complete(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.complete(CurrentUser.from(jwt).id(), id);
    }
}
