package com.peersphere.learning.question;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class QuestionDtos {

    private QuestionDtos() {
    }

    /** Code snippets go in the body. Images and documents are attached as links. */
    public record CreateQuestionRequest(
            @NotNull UUID subjectId,
            @Size(max = 100) String topic,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String body,
            @Size(max = 10) Set<@NotNull @Size(max = 500) @Pattern(regexp = "https?://\\S+") String> links) {
    }

    public record CreateAnswerRequest(@NotBlank @Size(max = 10000) String body) {
    }

    public record QuestionSummary(
            UUID id, UUID authorId, UUID subjectId, String topic, String title,
            int answerCount, boolean solved, Instant createdAt, Instant lastActivityAt) {

        static QuestionSummary from(Question q) {
            return new QuestionSummary(q.getId(), q.getAuthorId(), q.getSubjectId(), q.getTopic(), q.getTitle(),
                    q.getAnswerCount(), q.getAcceptedAnswerId() != null, q.getCreatedAt(), q.getLastActivityAt());
        }
    }

    public record AnswerResponse(
            UUID id, UUID authorId, String body, int voteCount, boolean accepted, boolean votedByMe,
            Instant createdAt) {

        static AnswerResponse from(Answer a, boolean accepted, boolean votedByMe) {
            return new AnswerResponse(a.getId(), a.getAuthorId(), a.getBody(), a.getVoteCount(),
                    accepted, votedByMe, a.getCreatedAt());
        }
    }

    public record QuestionDetail(QuestionSummary question, String body, Set<String> links,
                                 List<AnswerResponse> answers) {
    }
}
