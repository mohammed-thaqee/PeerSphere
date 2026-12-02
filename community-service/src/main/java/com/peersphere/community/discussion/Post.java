package com.peersphere.community.discussion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "community_id", nullable = false)
    private UUID communityId;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PostType type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 10000)
    private String body;

    @Column(name = "comment_count", nullable = false)
    private int commentCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    protected Post() {
    }

    public Post(UUID communityId, UUID authorId, PostType type, String title, String body, Instant now) {
        this.communityId = communityId;
        this.authorId = authorId;
        this.type = type;
        this.title = title;
        this.body = body;
        this.createdAt = now;
        this.lastActivityAt = now;
    }

    public void commentAdded(Instant now) {
        commentCount++;
        lastActivityAt = now;
    }

    public void commentRemoved() { commentCount--; }

    public UUID getId() { return id; }
    public UUID getCommunityId() { return communityId; }
    public UUID getAuthorId() { return authorId; }
    public PostType getType() { return type; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public int getCommentCount() { return commentCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActivityAt() { return lastActivityAt; }
}
