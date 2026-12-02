package com.peersphere.identity.admin;

import com.peersphere.identity.common.Emails;
import com.peersphere.identity.common.Passwords;
import com.peersphere.identity.config.AdminProperties;
import com.peersphere.identity.user.AccountStatus;
import com.peersphere.identity.user.Role;
import com.peersphere.identity.user.User;
import com.peersphere.identity.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Creates the first administrator from ADMIN_EMAIL and ADMIN_PASSWORD. Never modifies an existing account. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminProperties admin;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(AdminProperties admin, UserRepository users, PasswordEncoder passwordEncoder) {
        this.admin = admin;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!StringUtils.hasText(admin.email()) || !StringUtils.hasText(admin.password())) {
            return;
        }
        String email = Emails.normalize(admin.email());
        if (users.existsByEmail(email)) {
            return;
        }
        if (admin.password().length() < 12 || !Passwords.fitsBcrypt(admin.password())) {
            throw new IllegalStateException("ADMIN_PASSWORD must be at least 12 characters and at most 72 bytes");
        }
        users.save(new User(email, passwordEncoder.encode(admin.password()), "Administrator",
                Role.ADMIN, AccountStatus.ACTIVE));
        log.info("Created the initial administrator account");
    }
}
