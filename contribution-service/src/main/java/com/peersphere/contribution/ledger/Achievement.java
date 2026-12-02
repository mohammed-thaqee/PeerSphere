package com.peersphere.contribution.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "achievements")
public class Achievement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(name = "awarded_at", nullable = false)
    private Instant awardedAt;

    protected Achievement() {
    }

    public Achievement(UUID userId, String code, Instant now) {
        this.userId = userId;
        this.code = code;
        this.awardedAt = now;
    }

    public String getCode() { return code; }
    public Instant getAwardedAt() { return awardedAt; }
}
