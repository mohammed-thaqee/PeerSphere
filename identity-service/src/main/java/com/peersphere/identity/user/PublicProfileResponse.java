package com.peersphere.identity.user;

import java.util.Set;
import java.util.UUID;

/** What other signed-in members can see. No email or account state. */
public record PublicProfileResponse(
        UUID id, String fullName, Set<Role> roles,
        String department, Integer academicYear, Integer graduationYear, String bio,
        String currentOrganization, String professionalDomain, String experience,
        boolean willingToMentor, Set<String> skills, Set<String> interests) {

    public static PublicProfileResponse from(User u) {
        return new PublicProfileResponse(u.getId(), u.getFullName(), Set.copyOf(u.getRoles()),
                u.getDepartment(), u.getAcademicYear(), u.getGraduationYear(), u.getBio(),
                u.getCurrentOrganization(), u.getProfessionalDomain(), u.getExperience(),
                u.isWillingToMentor(), Set.copyOf(u.getSkills()), Set.copyOf(u.getInterests()));
    }
}
