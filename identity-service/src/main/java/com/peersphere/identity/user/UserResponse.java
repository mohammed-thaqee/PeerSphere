package com.peersphere.identity.user;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** The full view, for the account owner and administrators. */
public record UserResponse(
        UUID id, String email, String fullName, AccountStatus status, Set<Role> roles,
        String department, Integer academicYear, Integer graduationYear, String bio,
        String currentOrganization, String professionalDomain, String experience,
        boolean willingToMentor, Set<String> skills, Set<String> interests, Instant createdAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getStatus(), Set.copyOf(u.getRoles()),
                u.getDepartment(), u.getAcademicYear(), u.getGraduationYear(), u.getBio(),
                u.getCurrentOrganization(), u.getProfessionalDomain(), u.getExperience(),
                u.isWillingToMentor(), Set.copyOf(u.getSkills()), Set.copyOf(u.getInterests()), u.getCreatedAt());
    }
}
