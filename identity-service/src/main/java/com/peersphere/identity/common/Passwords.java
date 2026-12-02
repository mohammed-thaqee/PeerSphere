package com.peersphere.identity.common;

import java.nio.charset.StandardCharsets;

public final class Passwords {

    private Passwords() {
    }

    /** BCrypt only uses the first 72 bytes, so longer passwords are rejected. */
    public static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
