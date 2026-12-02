package com.peersphere.contribution.volunteering;

import com.peersphere.contribution.common.ApiException;
import com.peersphere.contribution.common.CurrentUser;
import com.peersphere.contribution.common.PageResponse;
import com.peersphere.contribution.ledger.Award;
import com.peersphere.contribution.ledger.ContributionService;
import com.peersphere.contribution.ledger.EventTypes;
import com.peersphere.contribution.volunteering.VolunteeringDtos.CreateOpportunityRequest;
import com.peersphere.contribution.volunteering.VolunteeringDtos.OpportunityDetail;
import com.peersphere.contribution.volunteering.VolunteeringDtos.OpportunitySummary;
import com.peersphere.contribution.volunteering.VolunteeringDtos.RegistrationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/**
 * Flow: register, take part, submit hours, a coordinator approves. Nobody can approve their own hours,
 * and points are awarded in the same transaction as the approval.
 */
@Service
@Transactional
public class VolunteeringService {

    private final OpportunityRepository opportunities;
    private final RegistrationRepository registrations;
    private final ContributionService contributions;
    private final Clock clock;

    public VolunteeringService(OpportunityRepository opportunities, RegistrationRepository registrations,
                               ContributionService contributions, Clock clock) {
        this.opportunities = opportunities;
        this.registrations = registrations;
        this.contributions = contributions;
        this.clock = clock;
    }

    public OpportunityDetail create(UUID userId, CreateOpportunityRequest request) {
        if (!request.startsAt().isAfter(clock.instant())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The start time must be in the future");
        }
        Opportunity saved = opportunities.save(new Opportunity(userId, request, clock.instant()));
        return new OpportunityDetail(OpportunitySummary.from(saved), saved.getDescription(), null);
    }

    @Transactional(readOnly = true)
    public PageResponse<OpportunitySummary> list(OpportunityStatus status, int page) {
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by(Sort.Order.desc("startsAt")));
        Page<Opportunity> result = status == null ? opportunities.findAll(request)
                : opportunities.findByStatus(status, request);
        return PageResponse.of(result, OpportunitySummary::from);
    }

    @Transactional(readOnly = true)
    public OpportunityDetail get(UUID userId, UUID opportunityId) {
        Opportunity opportunity = opportunities.findById(opportunityId).orElseThrow(VolunteeringService::notFound);
        RegistrationResponse mine = registrations.findByOpportunityIdAndUserId(opportunityId, userId)
                .map(RegistrationResponse::from).orElse(null);
        return new OpportunityDetail(OpportunitySummary.from(opportunity), opportunity.getDescription(), mine);
    }

    /** Safe to repeat: registering twice takes one place. */
    public RegistrationResponse register(UUID userId, UUID opportunityId) {
        Opportunity opportunity = opportunities.findByIdForUpdate(opportunityId)
                .orElseThrow(VolunteeringService::notFound);
        if (opportunity.getCreatorId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot volunteer for an opportunity you manage");
        }
        Registration existing = registrations.findByOpportunityIdAndUserId(opportunityId, userId).orElse(null);
        if (existing != null) {
            return RegistrationResponse.from(existing);
        }
        if (opportunity.getStatus() != OpportunityStatus.OPEN || opportunity.hasStarted(clock.instant())) {
            throw new ApiException(HttpStatus.CONFLICT, "Registration is closed for this opportunity");
        }
        if (opportunity.isFull()) {
            throw new ApiException(HttpStatus.CONFLICT, "This opportunity is full");
        }
        opportunity.seatTaken();
        return RegistrationResponse.from(registrations.save(new Registration(opportunityId, userId, clock.instant())));
    }

    /** Only before the opportunity starts and before any hours were submitted. */
    public void unregister(UUID userId, UUID opportunityId) {
        Opportunity opportunity = opportunities.findByIdForUpdate(opportunityId)
                .orElseThrow(VolunteeringService::notFound);
        registrations.findByOpportunityIdAndUserId(opportunityId, userId).ifPresent(registration -> {
            if (registration.getStatus() != RegistrationStatus.REGISTERED || opportunity.hasStarted(clock.instant())) {
                throw new ApiException(HttpStatus.CONFLICT, "You can no longer withdraw from this opportunity");
            }
            registrations.delete(registration);
            opportunity.seatReleased();
        });
    }

    /** After the start time; the claim cannot exceed the length of the opportunity. A rejected claim can be resubmitted. */
    public RegistrationResponse submit(UUID userId, UUID opportunityId, int minutes, String note) {
        Opportunity opportunity = opportunities.findById(opportunityId).orElseThrow(VolunteeringService::notFound);
        Registration registration = registrations.findByOpportunityIdAndUserId(opportunityId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "You are not registered"));
        Registration locked = registrations.findByIdForUpdate(registration.getId()).orElseThrow();
        if (!opportunity.hasStarted(clock.instant())) {
            throw new ApiException(HttpStatus.CONFLICT, "The opportunity has not started yet");
        }
        if (opportunity.getStatus() == OpportunityStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "The opportunity was cancelled");
        }
        if (minutes > opportunity.getDurationMinutes()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "You cannot claim more than the " + opportunity.getDurationMinutes() + " minutes it lasts");
        }
        if (locked.getStatus() != RegistrationStatus.REGISTERED && locked.getStatus() != RegistrationStatus.REJECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "Your hours are already " + locked.getStatus());
        }
        locked.submit(minutes, note == null || note.isBlank() ? null : note.strip(), clock.instant());
        return RegistrationResponse.from(locked);
    }

    @Transactional(readOnly = true)
    public PageResponse<RegistrationResponse> mine(UUID userId, int page) {
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by(Sort.Order.desc("registeredAt")));
        return PageResponse.of(registrations.findByUserId(userId, request), RegistrationResponse::from);
    }

    /** Coordinators of this opportunity, and admins. */
    @Transactional(readOnly = true)
    public PageResponse<RegistrationResponse> forOpportunity(CurrentUser user, UUID opportunityId,
                                                             RegistrationStatus status, int page) {
        requireManager(user, opportunities.findById(opportunityId).orElseThrow(VolunteeringService::notFound));
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by("registeredAt"));
        Page<Registration> result = status == null ? registrations.findByOpportunityId(opportunityId, request)
                : registrations.findByOpportunityIdAndStatus(opportunityId, status, request);
        return PageResponse.of(result, RegistrationResponse::from);
    }

    /** Safe to repeat: approving twice awards points once. */
    public RegistrationResponse approve(CurrentUser reviewer, UUID registrationId, Integer approvedMinutes,
                                        String comment) {
        Registration registration = registrations.findByIdForUpdate(registrationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Registration not found"));
        Opportunity opportunity = opportunities.findById(registration.getOpportunityId()).orElseThrow();
        requireManager(reviewer, opportunity);
        if (registration.getUserId().equals(reviewer.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot approve your own hours");
        }
        if (registration.getStatus() == RegistrationStatus.APPROVED) {
            return RegistrationResponse.from(registration);
        }
        requireSubmitted(registration);
        int claimed = registration.getClaimedMinutes();
        int minutes = approvedMinutes == null ? claimed : approvedMinutes;
        if (minutes > claimed) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot approve more than the " + claimed + " minutes claimed");
        }
        registration.approve(reviewer.id(), minutes, comment, clock.instant());
        contributions.award(new Award(UUID.randomUUID(), EventTypes.VOLUNTEERING_APPROVED, registration.getUserId(),
                registration.getId(), clock.instant(), minutes));
        return RegistrationResponse.from(registration);
    }

    public RegistrationResponse reject(CurrentUser reviewer, UUID registrationId, String comment) {
        Registration registration = registrations.findByIdForUpdate(registrationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Registration not found"));
        requireManager(reviewer, opportunities.findById(registration.getOpportunityId()).orElseThrow());
        if (registration.getUserId().equals(reviewer.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot review your own hours");
        }
        if (registration.getStatus() == RegistrationStatus.REJECTED) {
            return RegistrationResponse.from(registration);
        }
        requireSubmitted(registration);
        registration.reject(reviewer.id(), comment.strip(), clock.instant());
        return RegistrationResponse.from(registration);
    }

    /** Stops new sign-ups. Hours already approved stay. */
    public OpportunityDetail cancel(CurrentUser user, UUID opportunityId) {
        Opportunity opportunity = opportunities.findByIdForUpdate(opportunityId)
                .orElseThrow(VolunteeringService::notFound);
        requireManager(user, opportunity);
        opportunity.cancel();
        return new OpportunityDetail(OpportunitySummary.from(opportunity), opportunity.getDescription(), null);
    }

    private static void requireManager(CurrentUser user, Opportunity opportunity) {
        if (!user.admin() && !opportunity.getCreatorId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the coordinator who created this opportunity or an admin can do this");
        }
    }

    private static void requireSubmitted(Registration registration) {
        if (registration.getStatus() != RegistrationStatus.SUBMITTED) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The hours are " + registration.getStatus() + ", not waiting for review");
        }
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Opportunity not found");
    }
}
