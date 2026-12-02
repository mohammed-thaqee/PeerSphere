package com.peersphere.identity.user;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private AccountStatus status;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "role", nullable = false, length = 30)
    private Set<Role> roles = new HashSet<>();

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(length = 100)
    private String department;

    @Column(name = "academic_year")
    private Integer academicYear;

    @Column(name = "graduation_year")
    private Integer graduationYear;

    @Column(length = 1000)
    private String bio;

    @Column(name = "current_organization", length = 150)
    private String currentOrganization;

    @Column(name = "professional_domain", length = 150)
    private String professionalDomain;

    @Column(length = 2000)
    private String experience;

    @Column(name = "willing_to_mentor", nullable = false)
    private boolean willingToMentor;

    @ElementCollection
    @CollectionTable(name = "user_skills", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "skill", nullable = false, length = 50)
    private Set<String> skills = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "user_interests", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "interest", nullable = false, length = 50)
    private Set<String> interests = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    public User(String email, String passwordHash, String fullName, Role role, AccountStatus status) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.status = status;
        this.roles.add(role);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public void recordFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= maxAttempts) {
            lockedUntil = now.plus(lockDuration);
            failedLoginAttempts = 0;
        }
    }

    public void recordSuccessfulLogin() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }

    public void changePassword(String newHash) {
        passwordHash = newHash;
    }

    public void setStatus(AccountStatus status) {
        this.status = status;
    }

    public void replaceRoles(Set<Role> newRoles) {
        roles.clear();
        roles.addAll(newRoles);
    }

    public void updateProfile(ProfileUpdateRequest p) {
        fullName = p.fullName().strip();
        department = p.department();
        academicYear = p.academicYear();
        graduationYear = p.graduationYear();
        bio = p.bio();
        currentOrganization = p.currentOrganization();
        professionalDomain = p.professionalDomain();
        experience = p.experience();
        willingToMentor = Boolean.TRUE.equals(p.willingToMentor());
        replace(skills, p.skills());
        replace(interests, p.interests());
    }

    private static void replace(Set<String> target, Set<String> source) {
        target.clear();
        if (source != null) {
            source.forEach(value -> target.add(value.strip()));
        }
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public AccountStatus getStatus() { return status; }
    public Set<Role> getRoles() { return roles; }
    public String getDepartment() { return department; }
    public Integer getAcademicYear() { return academicYear; }
    public Integer getGraduationYear() { return graduationYear; }
    public String getBio() { return bio; }
    public String getCurrentOrganization() { return currentOrganization; }
    public String getProfessionalDomain() { return professionalDomain; }
    public String getExperience() { return experience; }
    public boolean isWillingToMentor() { return willingToMentor; }
    public Set<String> getSkills() { return skills; }
    public Set<String> getInterests() { return interests; }
    public Instant getCreatedAt() { return createdAt; }
}
