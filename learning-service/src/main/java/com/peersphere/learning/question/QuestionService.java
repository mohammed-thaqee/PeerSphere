package com.peersphere.learning.question;

import com.peersphere.learning.common.ApiException;
import com.peersphere.learning.common.PageResponse;
import com.peersphere.learning.event.EventRecorder;
import com.peersphere.learning.question.QuestionDtos.AnswerResponse;
import com.peersphere.learning.question.QuestionDtos.CreateAnswerRequest;
import com.peersphere.learning.question.QuestionDtos.CreateQuestionRequest;
import com.peersphere.learning.question.QuestionDtos.QuestionDetail;
import com.peersphere.learning.question.QuestionDtos.QuestionSummary;
import com.peersphere.learning.subject.SubjectRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class QuestionService {

    private final QuestionRepository questions;
    private final AnswerRepository answers;
    private final AnswerVoteRepository votes;
    private final SubjectRepository subjects;
    private final EventRecorder events;
    private final Clock clock;

    public QuestionService(QuestionRepository questions, AnswerRepository answers, AnswerVoteRepository votes,
                           SubjectRepository subjects, EventRecorder events, Clock clock) {
        this.questions = questions;
        this.answers = answers;
        this.votes = votes;
        this.subjects = subjects;
        this.events = events;
        this.clock = clock;
    }

    public QuestionDetail ask(UUID userId, CreateQuestionRequest request) {
        if (!subjects.existsById(request.subjectId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown subject");
        }
        Question saved = questions.save(new Question(userId, request.subjectId(), request.topic(),
                request.title().strip(), request.body(), request.links(), clock.instant()));
        return new QuestionDetail(QuestionSummary.from(saved), saved.getBody(),
                Set.copyOf(saved.getLinks()), List.of());
    }

    @Transactional(readOnly = true)
    public PageResponse<QuestionSummary> search(String text, UUID subjectId, String topic, Boolean solved,
                                                QuestionSort sort, int page) {
        Specification<Question> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (StringUtils.hasText(text)) {
                // Escape LIKE wildcards so the search text is matched literally.
                String escaped = text.strip().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern, '\\'),
                        cb.like(cb.lower(root.get("body")), pattern, '\\')));
            }
            if (subjectId != null) {
                where.add(cb.equal(root.get("subjectId"), subjectId));
            }
            if (StringUtils.hasText(topic)) {
                where.add(cb.equal(cb.lower(root.get("topic")), topic.strip().toLowerCase(Locale.ROOT)));
            }
            if (solved != null) {
                where.add(solved ? cb.isNotNull(root.get("acceptedAnswerId"))
                        : cb.isNull(root.get("acceptedAnswerId")));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        return PageResponse.of(questions.findAll(filter, PageRequest.of(page, PageResponse.SIZE, sort.sort())),
                QuestionSummary::from);
    }

    /** The accepted answer comes first, then the rest by votes. */
    @Transactional(readOnly = true)
    public QuestionDetail get(UUID userId, UUID questionId) {
        Question question = questions.findById(questionId).orElseThrow(() -> notFound("Question"));
        Set<UUID> mine = new HashSet<>(votes.findVotedAnswerIds(questionId, userId));
        List<AnswerResponse> list = answers.findByQuestionIdOrderByVoteCountDescCreatedAtAsc(questionId).stream()
                .map(a -> AnswerResponse.from(a, a.getId().equals(question.getAcceptedAnswerId()),
                        mine.contains(a.getId())))
                .sorted(Comparator.comparing((AnswerResponse a) -> !a.accepted()))
                .toList();
        return new QuestionDetail(QuestionSummary.from(question), question.getBody(),
                Set.copyOf(question.getLinks()), list);
    }

    public AnswerResponse answer(UUID userId, UUID questionId, CreateAnswerRequest request) {
        Question question = questions.findByIdForUpdate(questionId).orElseThrow(() -> notFound("Question"));
        Answer saved = answers.save(new Answer(questionId, userId, request.body(), clock.instant()));
        question.answerAdded(clock.instant());
        return AnswerResponse.from(saved, false, false);
    }

    /**
     * Only the person who asked can accept, never their own answer, and the choice is final.
     * Together these stop points being earned repeatedly from one question.
     */
    public void accept(UUID userId, UUID answerId) {
        Answer answer = answers.findById(answerId).orElseThrow(() -> notFound("Answer"));
        Question question = questions.findByIdForUpdate(answer.getQuestionId())
                .orElseThrow(() -> notFound("Question"));
        if (question.getAuthorId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "You cannot answer your own question");}
        if (!question.getAuthorId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the person who asked can accept an answer");
        }
        if (answer.getAuthorId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot accept your own answer");
        }
        if (answerId.equals(question.getAcceptedAnswerId())) {
            return;
        }
        if (question.getAcceptedAnswerId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "An answer has already been accepted");
        }
        question.accept(answerId, clock.instant());
        events.record("AnswerAccepted", answerId, answer.getAuthorId(),
                Map.of("questionId", question.getId().toString()));
    }

    /** Safe to repeat: a user has at most one vote per answer. */
    public void upvote(UUID userId, UUID answerId) {
        Answer answer = answers.findByIdForUpdate(answerId).orElseThrow(() -> notFound("Answer"));
        if (answer.getAuthorId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot upvote your own answer");
        }
        if (votes.findByAnswerIdAndUserId(answerId, userId).isEmpty()) {
            votes.save(new AnswerVote(answerId, userId));
            answer.addVote();
        }
    }

    public void removeVote(UUID userId, UUID answerId) {
        Answer answer = answers.findByIdForUpdate(answerId).orElseThrow(() -> notFound("Answer"));
        votes.findByAnswerIdAndUserId(answerId, userId).ifPresent(vote -> {
            votes.delete(vote);
            answer.removeVote();
        });
    }

    private static ApiException notFound(String what) {
        return new ApiException(HttpStatus.NOT_FOUND, what + " not found");
    }
}
