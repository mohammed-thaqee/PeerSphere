package com.peersphere.identity.auth;

import com.peersphere.identity.common.ApiException;
import com.peersphere.identity.common.Emails;
import com.peersphere.identity.common.Passwords;
import com.peersphere.identity.config.LoginProperties;
import com.peersphere.identity.config.RegistrationProperties;
import com.peersphere.identity.security.TokenService;
import com.peersphere.identity.user.AccountStatus;
import com.peersphere.identity.user.Role;
import com.peersphere.identity.user.User;
import com.peersphere.identity.user.UserRepository;
import com.peersphere.identity.user.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final LoginProperties loginProperties;
    private final RegistrationProperties registration;
    /** Checked when no user matches, so unknown emails take as long as wrong passwords. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens,
                       LoginProperties loginProperties, RegistrationProperties registration) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.loginProperties = loginProperties;
        this.registration = registration;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = Emails.normalize(request.email());
        boolean student = request.accountType() == RegisterRequest.AccountType.STUDENT;
        if (student && !email.endsWith("@" + Emails.normalize(registration.studentEmailDomain()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Students must register with their @" + registration.studentEmailDomain() + " email");
        }
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        User user = new User(email,
                passwordEncoder.encode(request.password()),
                request.fullName().strip(),
                student ? Role.STUDENT : Role.ALUMNI,
                student ? AccountStatus.ACTIVE : AccountStatus.PENDING_VERIFICATION);
        return UserResponse.from(users.saveAndFlush(user));
    }

    // noRollbackFor: the failed-attempt count must be saved even though the request fails.
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse login(LoginRequest request) {
        User user = users.findByEmailForLogin(Emails.normalize(request.email())).orElse(null);
        boolean usablePassword = Passwords.fitsBcrypt(request.password());
        boolean matches = passwordEncoder.matches(
                usablePassword ? request.password() : "invalid",
                user != null ? user.getPasswordHash() : dummyHash);

        Instant now = Instant.now();
        if (user == null || user.isLocked(now)) {
            throw invalidCredentials();
        }
        if (!usablePassword || !matches) {
            user.recordFailedLogin(now, loginProperties.maxFailedAttempts(), loginProperties.lockDuration());
            throw invalidCredentials();
        }
        user.recordSuccessfulLogin();

        // Revealed only to someone who knows the password.
        if (user.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is waiting for administrator verification");
        }
        if (user.getStatus() == AccountStatus.SUSPENDED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is suspended");
        }
        // Map first: this loads the lazy collections inside the transaction.
        UserResponse response = UserResponse.from(user);
        return new LoginResponse(tokens.issue(user), "Bearer", tokens.ttlSeconds(), response);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }
}
