package com.peersphere.community.community;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "communities")
public class Community {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(length = 50)
    private String category;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "member_count", nullable = false)
    private int memberCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Community() {
    }

    public Community(String name, String description, String category, UUID ownerId, Instant now) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.ownerId = ownerId;
        this.createdAt = now;
    }

    public void memberJoined() { memberCount++; }
    public void memberLeft() { memberCount--; }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public UUID getOwnerId() { return ownerId; }
    public int getMemberCount() { return memberCount; }
    public Instant getCreatedAt() { return createdAt; }
}
