package com.peersphere.learning.classes;

import com.peersphere.learning.classes.ClassDtos.ClassDetail;
import com.peersphere.learning.classes.ClassDtos.ClassSummary;
import com.peersphere.learning.classes.ClassDtos.CreateClassRequest;
import com.peersphere.learning.classes.ClassDtos.EnrollmentResponse;
import com.peersphere.learning.common.ApiException;
import com.peersphere.learning.common.CurrentUser;
import com.peersphere.learning.common.PageResponse;
import com.peersphere.learning.event.EventRecorder;
import com.peersphere.learning.subject.SubjectRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class ClassService {

    private final ClassRepository classes;
    private final EnrollmentRepository enrollments;
    private final SubjectRepository subjects;
    private final EventRecorder events;
    private final Clock clock;

    public ClassService(ClassRepository classes, EnrollmentRepository enrollments, SubjectRepository subjects,
                        EventRecorder events, Clock clock) {
        this.classes = classes;
        this.enrollments = enrollments;
        this.subjects = subjects;
        this.events = events;
        this.clock = clock;
    }

    public ClassDetail create(UUID userId, CreateClassRequest request) {
        if (!subjects.existsById(request.subjectId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown subject");
        }
        if (!request.startsAt().isAfter(clock.instant())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The start time must be in the future");
        }
        return detail(classes.save(new ClassSession(userId, request, clock.instant())), userId);
    }

    @Transactional(readOnly = true)
    public PageResponse<ClassSummary> search(UUID userId, UUID subjectId, ClassStatus status, ClassView view,
                                             int page) {
        Specification<ClassSession> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (subjectId != null) {
                where.add(cb.equal(root.get("subjectId"), subjectId));
            }
            if (status != null) {
                where.add(cb.equal(root.get("status"), status));
            }
            if (view == ClassView.TEACHING) {
                where.add(cb.equal(root.get("instructorId"), userId));
            } else if (view == ClassView.ENROLLED) {
                Subquery<UUID> mine = query.subquery(UUID.class);
                Root<Enrollment> enrollment = mine.from(Enrollment.class);
                mine.select(enrollment.get("classId")).where(cb.equal(enrollment.get("userId"), userId));
                where.add(root.get("id").in(mine));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        PageRequest request = PageRequest.of(page, PageResponse.SIZE, Sort.by("startsAt"));
        return PageResponse.of(classes.findAll(filter, request), ClassSummary::from);
    }

    @Transactional(readOnly = true)
    public ClassDetail get(UUID userId, UUID classId) {
        return detail(classes.findById(classId).orElseThrow(ClassService::notFound), userId);
    }

    /** Safe to repeat: enrolling twice takes one seat. */
    public ClassDetail enroll(UUID userId, UUID classId) {
        ClassSession session = locked(classId);
        if (session.getInstructorId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot enrol in your own class");
        }
        requireOpen(session);
        if (!enrollments.existsByClassIdAndUserId(classId, userId)) {
            if (session.isFull()) {
                throw new ApiException(HttpStatus.CONFLICT, "The class is full");
            }
            enrollments.save(new Enrollment(classId, userId, clock.instant()));
            session.seatTaken();
        }
        return detail(session, userId);
    }

    public void withdraw(UUID userId, UUID classId) {
        ClassSession session = locked(classId);
        requireOpen(session);
        enrollments.findByClassIdAndUserId(classId, userId).ifPresent(enrollment -> {
            enrollments.delete(enrollment);
            session.seatReleased();
        });
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> roster(CurrentUser user, UUID classId) {
        requireOwner(user, classes.findById(classId).orElseThrow(ClassService::notFound));
        return enrollments.findByClassIdOrderByEnrolledAtAsc(classId).stream()
                .map(e -> new EnrollmentResponse(e.getUserId(), e.getEnrolledAt()))
                .toList();
    }

    /** Only the instructor, only after the scheduled end, and only if someone enrolled. */
    public ClassDetail complete(UUID userId, UUID classId) {
        ClassSession session = locked(classId);
        if (!session.getInstructorId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the instructor can complete the class");
        }
        if (session.getStatus() == ClassStatus.COMPLETED) {
            return detail(session, userId);
        }
        if (session.getStatus() == ClassStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "The class was cancelled");
        }
        if (clock.instant().isBefore(session.endsAt())) {
            throw new ApiException(HttpStatus.CONFLICT, "The class has not finished yet");
        }
        if (session.getEnrolledCount() == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Nobody enrolled in this class");
        }
        session.complete();
        events.record("ClassCompleted", classId, userId,
                Map.of("enrolledCount", session.getEnrolledCount()));
        return detail(session, userId);
    }

    public ClassDetail cancel(CurrentUser user, UUID classId) {
        ClassSession session = locked(classId);
        requireOwner(user, session);
        if (session.getStatus() == ClassStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "A completed class cannot be cancelled");
        }
        session.cancel();
        return detail(session, user.id());
    }

    private ClassSession locked(UUID classId) {
        return classes.findByIdForUpdate(classId).orElseThrow(ClassService::notFound);
    }

    private void requireOpen(ClassSession session) {
        if (session.getStatus() != ClassStatus.SCHEDULED || session.hasStarted(clock.instant())) {
            throw new ApiException(HttpStatus.CONFLICT, "Enrolment is closed for this class");
        }
    }

    private static void requireOwner(CurrentUser user, ClassSession session) {
        if (!user.admin() && !session.getInstructorId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the instructor or an admin can do this");
        }
    }

    private ClassDetail detail(ClassSession session, UUID userId) {
        boolean enrolled = enrollments.existsByClassIdAndUserId(session.getId(), userId);
        boolean canJoin = enrolled || session.getInstructorId().equals(userId);
        return new ClassDetail(ClassSummary.from(session), session.getDescription(), session.getPrerequisites(),
                Set.copyOf(session.getResources()), enrolled, canJoin ? session.getMeetingLink() : null);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Class not found");
    }
}
