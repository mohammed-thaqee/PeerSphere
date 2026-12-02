package com.peersphere.identity.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** Full replacement of the profile: omitted optional fields are cleared. */
public record ProfileUpdateRequest(
        @NotBlank @Size(max = 100) String fullName,
        @Size(max = 100) String department,
        @Min(1) @Max(6) Integer academicYear,
        @Min(1950) @Max(2100) Integer graduationYear,
        @Size(max = 1000) String bio,
        @Size(max = 150) String currentOrganization,
        @Size(max = 150) String professionalDomain,
        @Size(max = 2000) String experience,
        Boolean willingToMentor,
        @Size(max = 30) Set<@NotBlank @Size(max = 50) String> skills,
        @Size(max = 30) Set<@NotBlank @Size(max = 50) String> interests) {
}
