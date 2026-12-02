package com.peersphere.learning.question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "answers")
public class Answer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(nullable = false, length = 10000)
    private String body;

    @Column(name = "vote_count", nullable = false)
    private int voteCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Answer() {
    }

    public Answer(UUID questionId, UUID authorId, String body, Instant now) {
        this.questionId = questionId;
        this.authorId = authorId;
        this.body = body;
        this.createdAt = now;
    }

    public void addVote() { voteCount++; }
    public void removeVote() { voteCount--; }

    public UUID getId() { return id; }
    public UUID getQuestionId() { return questionId; }
    public UUID getAuthorId() { return authorId; }
    public String getBody() { return body; }
    public int getVoteCount() { return voteCount; }
    public Instant getCreatedAt() { return createdAt; }
}
