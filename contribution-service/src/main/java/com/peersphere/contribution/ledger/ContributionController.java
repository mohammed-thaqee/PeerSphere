package com.peersphere.contribution.ledger;

import com.peersphere.contribution.common.CurrentUser;
import com.peersphere.contribution.common.PageResponse;
import com.peersphere.contribution.ledger.ContributionDtos.HistoryEntry;
import com.peersphere.contribution.ledger.ContributionDtos.LeaderboardEntry;
import com.peersphere.contribution.ledger.ContributionDtos.ProfileResponse;
import com.peersphere.contribution.ledger.ContributionDtos.RuleResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ContributionController {

    public record RuleRequest(@NotNull @Min(0) @Max(1000) Integer points, @Min(1) @Max(1000) Integer maxPerDay) {
    }

    private final ProfileService service;

    public ContributionController(ProfileService service) {
        this.service = service;
    }

    @GetMapping("/contributions/me")
    public ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.profile(CurrentUser.from(jwt).id());
    }

    @GetMapping("/contributions/users/{id}")
    public ProfileResponse user(@PathVariable("id") UUID id) {
        return service.profile(id);
    }

    @GetMapping("/contributions/me/history")
    public PageResponse<HistoryEntry> history(@AuthenticationPrincipal Jwt jwt,
                                              @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.history(CurrentUser.from(jwt).id(), Math.max(page, 0));
    }

    @GetMapping("/leaderboard")
    public PageResponse<LeaderboardEntry> leaderboard(@RequestParam(name = "page", defaultValue = "0") int page) {
        return service.leaderboard(Math.max(page, 0));
    }

    @GetMapping("/admin/point-rules")
    public List<RuleResponse> rules() {
        return service.rules();
    }

    /** Changes apply to events processed from now on. maxPerDay is omitted for no limit. */
    @PutMapping("/admin/point-rules/{eventType}")
    public RuleResponse updateRule(@PathVariable("eventType") String eventType, @Valid @RequestBody RuleRequest request) {
        return service.updateRule(eventType, request.points(), request.maxPerDay());
    }
}
