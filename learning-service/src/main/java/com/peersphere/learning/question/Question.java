package com.peersphere.learning.question;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(length = 100)
    private String topic;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 10000)
    private String body;

    @Column(name = "accepted_answer_id")
    private UUID acceptedAnswerId;

    @Column(name = "answer_count", nullable = false)
    private int answerCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    @ElementCollection
    @CollectionTable(name = "question_links", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "url", nullable = false, length = 500)
    private Set<String> links = new HashSet<>();

    protected Question() {
    }

    public Question(UUID authorId, UUID subjectId, String topic, String title, String body,
                    Set<String> links, Instant now) {
        this.authorId = authorId;
        this.subjectId = subjectId;
        this.topic = topic;
        this.title = title;
        this.body = body;
        if (links != null) {
            this.links.addAll(links);
        }
        this.createdAt = now;
        this.lastActivityAt = now;
    }

    public void answerAdded(Instant now) {
        answerCount++;
        lastActivityAt = now;
    }

    public void accept(UUID answerId, Instant now) {
        acceptedAnswerId = answerId;
        lastActivityAt = now;
    }

    public UUID getId() { return id; }
    public UUID getAuthorId() { return authorId; }
    public UUID getSubjectId() { return subjectId; }
    public String getTopic() { return topic; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public UUID getAcceptedAnswerId() { return acceptedAnswerId; }
    public int getAnswerCount() { return answerCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActivityAt() { return lastActivityAt; }
    public Set<String> getLinks() { return links; }
}
