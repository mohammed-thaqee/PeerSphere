package com.peersphere.contribution.volunteering;

import com.peersphere.contribution.common.CurrentUser;
import com.peersphere.contribution.common.PageResponse;
import com.peersphere.contribution.volunteering.VolunteeringDtos.ApproveRequest;
import com.peersphere.contribution.volunteering.VolunteeringDtos.CreateOpportunityRequest;
import com.peersphere.contribution.volunteering.VolunteeringDtos.OpportunityDetail;
import com.peersphere.contribution.volunteering.VolunteeringDtos.OpportunitySummary;
import com.peersphere.contribution.volunteering.VolunteeringDtos.RegistrationResponse;
import com.peersphere.contribution.volunteering.VolunteeringDtos.RejectRequest;
import com.peersphere.contribution.volunteering.VolunteeringDtos.SubmitRequest;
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
@RequestMapping("/api/volunteering")
public class VolunteeringController {

    private final VolunteeringService service;

    public VolunteeringController(VolunteeringService service) {
        this.service = service;
    }

    @PostMapping("/opportunities")
    @ResponseStatus(HttpStatus.CREATED)
    public OpportunityDetail create(@AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody CreateOpportunityRequest request) {
        return service.create(CurrentUser.from(jwt).id(), request);
    }

    @GetMapping("/opportunities")
    public PageResponse<OpportunitySummary> list(@RequestParam(name = "status", required = false) OpportunityStatus status,
                                                 @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(status, Math.max(page, 0));
    }

    @GetMapping("/opportunities/{id}")
    public OpportunityDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.get(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/opportunities/{id}/cancel")
    public OpportunityDetail cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.cancel(CurrentUser.from(jwt), id);
    }

    @PutMapping("/opportunities/{id}/registration")
    public RegistrationResponse register(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.register(CurrentUser.from(jwt).id(), id);
    }

    @DeleteMapping("/opportunities/{id}/registration")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregister(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.unregister(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/opportunities/{id}/registration/submit")
    public RegistrationResponse submit(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                       @Valid @RequestBody SubmitRequest request) {
        return service.submit(CurrentUser.from(jwt).id(), id, request.minutes(), request.note());
    }

    @GetMapping("/registrations/mine")
    public PageResponse<RegistrationResponse> mine(@AuthenticationPrincipal Jwt jwt,
                                                   @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.mine(CurrentUser.from(jwt).id(), Math.max(page, 0));
    }

    @GetMapping("/opportunities/{id}/registrations")
    public PageResponse<RegistrationResponse> forOpportunity(
            @AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
            @RequestParam(name = "status", required = false) RegistrationStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.forOpportunity(CurrentUser.from(jwt), id, status, Math.max(page, 0));
    }

    @PostMapping("/registrations/{id}/approve")
    public RegistrationResponse approve(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                        @Valid @RequestBody(required = false) ApproveRequest request) {
        ApproveRequest body = request == null ? new ApproveRequest(null, null) : request;
        return service.approve(CurrentUser.from(jwt), id, body.approvedMinutes(), body.comment());
    }

    @PostMapping("/registrations/{id}/reject")
    public RegistrationResponse reject(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                       @Valid @RequestBody RejectRequest request) {
        return service.reject(CurrentUser.from(jwt), id, request.comment());
    }
}
