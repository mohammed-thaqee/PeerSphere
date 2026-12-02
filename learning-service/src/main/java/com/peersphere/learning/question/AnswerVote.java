package com.peersphere.learning.question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "answer_votes")
public class AnswerVote {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "answer_id", nullable = false)
    private UUID answerId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    protected AnswerVote() {
    }

    public AnswerVote(UUID answerId, UUID userId) {
        this.answerId = answerId;
        this.userId = userId;
    }

    public UUID getAnswerId() { return answerId; }
}
