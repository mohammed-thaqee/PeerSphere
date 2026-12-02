package com.peersphere.contribution.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "point_rules")
public class PointRule {

    @Id
    @Column(name = "event_type", length = 50)
    private String eventType;

    @Column(nullable = false)
    private int points;

    @Column(name = "max_per_day")
    private Integer maxPerDay;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PointRule() {
    }

    public void update(int points, Integer maxPerDay, Instant now) {
        this.points = points;
        this.maxPerDay = maxPerDay;
        this.updatedAt = now;
    }

    public String getEventType() { return eventType; }
    public int getPoints() { return points; }
    public Integer getMaxPerDay() { return maxPerDay; }
    public Instant getUpdatedAt() { return updatedAt; }
}
