package com.peersphere.community.activity;

import com.peersphere.community.activity.ActivityDtos.CreateEventRequest;
import com.peersphere.community.activity.ActivityDtos.EventDetail;
import com.peersphere.community.activity.ActivityDtos.EventSummary;
import com.peersphere.community.common.ApiException;
import com.peersphere.community.common.PageResponse;
import com.peersphere.community.community.Membership;
import com.peersphere.community.community.MembershipGuard;
import com.peersphere.community.event.EventRecorder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
public class ActivityService {

    private final EventRepository events;
    private final RsvpRepository rsvps;
    private final MembershipGuard guard;
    private final EventRecorder recorder;
    private final Clock clock;

    public ActivityService(EventRepository events, RsvpRepository rsvps, MembershipGuard guard,
                           EventRecorder recorder, Clock clock) {
        this.events = events;
        this.rsvps = rsvps;
        this.guard = guard;
        this.recorder = recorder;
        this.clock = clock;
    }

    /** Owner or moderator only. */
    public EventDetail create(UUID userId, UUID communityId, CreateEventRequest request) {
        guard.requireStaff(communityId, userId);
        if (!request.startsAt().isAfter(clock.instant())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The start time must be in the future");
        }
        CommunityEvent saved = events.save(new CommunityEvent(communityId, userId, request, clock.instant()));
        return detail(saved, userId);
    }

    @Transactional(readOnly = true)
    public PageResponse<EventSummary> list(UUID userId, UUID communityId, EventStatus status, int page) {
        guard.requireMember(communityId, userId);
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by(Sort.Order.desc("startsAt")));
        Page<CommunityEvent> result = status == null
                ? events.findByCommunityId(communityId, request)
                : events.findByCommunityIdAndStatus(communityId, status, request);
        return PageResponse.of(result, EventSummary::from);
    }

    @Transactional(readOnly = true)
    public EventDetail get(UUID userId, UUID eventId) {
        CommunityEvent event = events.findById(eventId).orElseThrow(ActivityService::notFound);
        guard.requireMember(event.getCommunityId(), userId);
        return detail(event, userId);
    }

    /** Safe to repeat: one RSVP per member. */
    public EventDetail rsvp(UUID userId, UUID eventId) {
        CommunityEvent event = events.findByIdForUpdate(eventId).orElseThrow(ActivityService::notFound);
        guard.requireMember(event.getCommunityId(), userId);
        if (event.getOrganizerId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You are the organizer of this event");
        }
        requireOpen(event);
        if (rsvps.findByEventIdAndUserId(eventId, userId).isEmpty()) {
            rsvps.save(new EventRsvp(eventId, userId));
            event.rsvpAdded();
        }
        return detail(event, userId);
    }

    public void cancelRsvp(UUID userId, UUID eventId) {
        CommunityEvent event = events.findByIdForUpdate(eventId).orElseThrow(ActivityService::notFound);
        guard.requireMember(event.getCommunityId(), userId);
        requireOpen(event);
        rsvps.findByEventIdAndUserId(eventId, userId).ifPresent(rsvp -> {
            rsvps.delete(rsvp);
            event.rsvpRemoved();
        });
    }

    /** Only the organizer, only after the scheduled end, and only if someone else said they would attend. */
    public EventDetail complete(UUID userId, UUID eventId) {
        CommunityEvent event = events.findByIdForUpdate(eventId).orElseThrow(ActivityService::notFound);
        if (!event.getOrganizerId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the organizer can complete the event");
        }
        if (event.getStatus() == EventStatus.COMPLETED) {
            return detail(event, userId);
        }
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "The event was cancelled");
        }
        if (clock.instant().isBefore(event.endsAt())) {
            throw new ApiException(HttpStatus.CONFLICT, "The event has not finished yet");
        }
        if (event.getRsvpCount() == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Nobody registered for this event");
        }
        event.complete();
        recorder.record("CommunityEventCompleted", eventId, userId,
                Map.of("communityId", event.getCommunityId().toString(), "rsvpCount", event.getRsvpCount()));
        return detail(event, userId);
    }

    /** The organizer, the owner or a moderator can cancel. */
    public EventDetail cancel(UUID userId, UUID eventId) {
        CommunityEvent event = events.findByIdForUpdate(eventId).orElseThrow(ActivityService::notFound);
        Membership membership = guard.requireMember(event.getCommunityId(), userId);
        if (!event.getOrganizerId().equals(userId) && !membership.isStaff()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot cancel this event");
        }
        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "A completed event cannot be cancelled");
        }
        event.cancel();
        return detail(event, userId);
    }

    private void requireOpen(CommunityEvent event) {
        if (event.getStatus() != EventStatus.SCHEDULED || event.hasStarted(clock.instant())) {
            throw new ApiException(HttpStatus.CONFLICT, "Registration is closed for this event");
        }
    }

    private EventDetail detail(CommunityEvent event, UUID userId) {
        boolean attending = rsvps.findByEventIdAndUserId(event.getId(), userId).isPresent();
        return new EventDetail(EventSummary.from(event), event.getDescription(), event.getLocation(), attending);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Event not found");
    }
}
