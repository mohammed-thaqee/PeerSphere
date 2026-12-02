package com.peersphere.community.mentorship;

import com.peersphere.community.client.IdentityClient;
import com.peersphere.community.client.IdentityClient.MentorProfile;
import com.peersphere.community.common.ApiException;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.event.EventRecorder;
import com.peersphere.community.mentorship.MentorshipDtos.CreateRequest;
import com.peersphere.community.mentorship.MentorshipDtos.RequestResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lifecycle: PENDING, then the mentor accepts or declines (the mentee can cancel while pending);
 * after an accepted mentorship the mentee confirms it is COMPLETED. The mentor earns the
 * contribution only on the mentee's confirmation, so nobody can award points to themselves.
 */
@Service
public class MentorshipService {

    private final MentorshipRepository requests;
    private final IdentityClient identity;
    private final EventRecorder events;
    private final Clock clock;

    public MentorshipService(MentorshipRepository requests, IdentityClient identity, EventRecorder events,
                             Clock clock) {
        this.requests = requests;
        this.identity = identity;
        this.events = events;
        this.clock = clock;
    }

    /** Not transactional: the call to the Identity Service must not hold a database connection open. */
    public RequestResponse request(UUID menteeId, String bearerToken, CreateRequest request) {
        if (request.mentorId().equals(menteeId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot request yourself as a mentor");
        }
        MentorProfile mentor = identity.findProfile(request.mentorId(), bearerToken)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Mentor not found"));
        if (!mentor.willingToMentor()) {
            throw new ApiException(HttpStatus.CONFLICT, "This person is not accepting mentees");
        }
        if (requests.existsByMenteeIdAndMentorIdAndStatusIn(menteeId, request.mentorId(),
                List.of(MentorshipStatus.PENDING, MentorshipStatus.ACCEPTED))) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have an open request with this mentor");
        }
        return RequestResponse.from(requests.save(
                new MentorshipRequest(menteeId, request.mentorId(), request.message().strip(), clock.instant())));
    }

    @Transactional(readOnly = true)
    public PageResponse<RequestResponse> list(UUID userId, MentorshipView view, MentorshipStatus status, int page) {
        PageRequest paging = PageRequest.of(page, PageResponse.SIZE, Sort.by(Sort.Order.desc("createdAt")));
        Page<MentorshipRequest> result;
        if (view == MentorshipView.INCOMING) {
            result = status == null ? requests.findByMentorId(userId, paging)
                    : requests.findByMentorIdAndStatus(userId, status, paging);
        } else {
            result = status == null ? requests.findByMenteeId(userId, paging)
                    : requests.findByMenteeIdAndStatus(userId, status, paging);
        }
        return PageResponse.of(result, RequestResponse::from);
    }

    @Transactional
    public RequestResponse accept(UUID userId, UUID requestId) {
        return respond(userId, requestId, MentorshipStatus.ACCEPTED);
    }

    @Transactional
    public RequestResponse decline(UUID userId, UUID requestId) {
        return respond(userId, requestId, MentorshipStatus.DECLINED);
    }

    @Transactional
    public RequestResponse cancel(UUID userId, UUID requestId) {
        MentorshipRequest request = locked(requestId);
        requireParty(request.getMenteeId(), userId, "Only the mentee can cancel the request");
        if (request.getStatus() == MentorshipStatus.CANCELLED) {
            return RequestResponse.from(request);
        }
        requireStatus(request, MentorshipStatus.PENDING);
        request.moveTo(MentorshipStatus.CANCELLED, clock.instant());
        return RequestResponse.from(request);
    }

    /** Mentee only, and only after the mentor has accepted. Safe to repeat. */
    @Transactional
    public RequestResponse complete(UUID userId, UUID requestId) {
        MentorshipRequest request = locked(requestId);
        requireParty(request.getMenteeId(), userId, "Only the mentee can confirm a completed mentorship");
        if (request.getStatus() == MentorshipStatus.COMPLETED) {
            return RequestResponse.from(request);
        }
        requireStatus(request, MentorshipStatus.ACCEPTED);
        request.moveTo(MentorshipStatus.COMPLETED, clock.instant());
        events.record("MentorshipCompleted", request.getId(), request.getMentorId(),
                Map.of("menteeId", request.getMenteeId().toString()));
        return RequestResponse.from(request);
    }

    private RequestResponse respond(UUID userId, UUID requestId, MentorshipStatus outcome) {
        MentorshipRequest request = locked(requestId);
        requireParty(request.getMentorId(), userId, "Only the mentor can respond to the request");
        if (request.getStatus() == outcome) {
            return RequestResponse.from(request);
        }
        requireStatus(request, MentorshipStatus.PENDING);
        request.moveTo(outcome, clock.instant());
        return RequestResponse.from(request);
    }

    private MentorshipRequest locked(UUID id) {
        return requests.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Request not found"));
    }

    private static void requireParty(UUID expected, UUID actual, String message) {
        if (!expected.equals(actual)) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
    }

    private static void requireStatus(MentorshipRequest request, MentorshipStatus expected) {
        if (request.getStatus() != expected) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The request is " + request.getStatus() + ", not " + expected);
        }
    }
}
