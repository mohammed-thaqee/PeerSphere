package com.peersphere.community.activity;

import com.peersphere.community.activity.ActivityDtos.CreateEventRequest;
import com.peersphere.community.activity.ActivityDtos.EventDetail;
import com.peersphere.community.activity.ActivityDtos.EventSummary;
import com.peersphere.community.common.CurrentUser;
import com.peersphere.community.common.PageResponse;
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
@RequestMapping("/api")
public class ActivityController {

    private final ActivityService service;

    public ActivityController(ActivityService service) {
        this.service = service;
    }

    @PostMapping("/communities/{id}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventDetail create(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                              @Valid @RequestBody CreateEventRequest request) {
        return service.create(CurrentUser.from(jwt).id(), id, request);
    }

    @GetMapping("/communities/{id}/events")
    public PageResponse<EventSummary> list(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                           @RequestParam(name = "status", required = false) EventStatus status,
                                           @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(CurrentUser.from(jwt).id(), id, status, Math.max(page, 0));
    }

    @GetMapping("/events/{id}")
    public EventDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.get(CurrentUser.from(jwt).id(), id);
    }

    @PutMapping("/events/{id}/rsvp")
    public EventDetail rsvp(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.rsvp(CurrentUser.from(jwt).id(), id);
    }

    @DeleteMapping("/events/{id}/rsvp")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelRsvp(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.cancelRsvp(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/events/{id}/complete")
    public EventDetail complete(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.complete(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/events/{id}/cancel")
    public EventDetail cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.cancel(CurrentUser.from(jwt).id(), id);
    }
}
