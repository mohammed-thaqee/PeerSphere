package com.peersphere.identity.auth;

import com.peersphere.identity.common.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @ValidPassword String password,
        @NotBlank @Size(max = 100) String fullName,
        @NotNull AccountType accountType) {

    /** Only these two can be self-selected. Coordinator and admin are granted by an admin. */
    public enum AccountType {
        STUDENT, ALUMNI
    }
}
