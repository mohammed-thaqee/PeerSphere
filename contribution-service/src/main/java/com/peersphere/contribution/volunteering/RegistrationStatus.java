package com.peersphere.contribution.volunteering;

public enum RegistrationStatus {
    /** Signed up, hours not yet submitted. */
    REGISTERED,
    /** Hours submitted, waiting for a coordinator. */
    SUBMITTED,
    APPROVED,
    /** Can be corrected and submitted again. */
    REJECTED
}
