package com.placemate.security;

import com.placemate.config.AdminProperties;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.UserRepository;
import com.placemate.validation.PasswordPolicy;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Gives the administrator account its password at application start, from the ADMIN_PASSWORD environment
 * variable. Admins can never register through the API and no password is stored in source or migrations
 * (the seeded admin has an unusable placeholder hash that starts with "!").
 *
 * Behaviour (safe to run on every start):
 *  - ADMIN_PASSWORD not set                      -> nothing happens;
 *  - password breaks the password policy         -> startup FAILS (a weak admin password is never accepted);
 *  - admin exists with the placeholder hash      -> the hash is set;
 *  - admin exists with a real hash               -> left untouched, so a password the admin changed later is
 *                                                   not reset by the environment variable on every restart;
 *  - no user with ADMIN_EMAIL                    -> an enabled ADMIN account is created;
 *  - that email belongs to a non-admin account   -> startup FAILS (we never promote an existing user).
 *
 * ApplicationRunner = Spring Boot calls run() once, right after the application context has started.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    /** Seed data uses hashes starting with "!" which can never be a BCrypt hash. */
    private static final String PLACEHOLDER_PREFIX = "!";

    private final AdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrapRunner(AdminProperties properties, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.hasPassword()) {
            log.info("ADMIN_PASSWORD is not set: admin bootstrap skipped");
            return;
        }
        String email = properties.email().trim().toLowerCase(Locale.ROOT);
        requireStrongPassword(properties.password(), email);

        Optional<User> existing = userRepository.findByEmailIgnoreCase(email);
        if (existing.isEmpty()) {
            User admin = new User();
            admin.setEmail(email);
            admin.setPasswordHash(passwordEncoder.encode(properties.password()));
            admin.setRole(UserRole.ADMIN);
            admin.setEnabled(true);
            userRepository.save(admin);
            log.info("Admin account created for the configured admin email");
            return;
        }

        User user = existing.get();
        if (user.getRole() != UserRole.ADMIN) {
            throw new IllegalStateException(
                    "ADMIN_EMAIL belongs to an existing non-admin account; refusing to give it admin rights");
        }
        if (user.getPasswordHash().startsWith(PLACEHOLDER_PREFIX)) {
            user.setPasswordHash(passwordEncoder.encode(properties.password()));
            userRepository.save(user);
            log.info("Admin password initialised from ADMIN_PASSWORD");
        } else {
            log.info("Admin account already has a password: left unchanged");
        }
    }

    /** Fails with a message that never contains the password itself. */
    private static void requireStrongPassword(String password, String email) {
        List<String> problems = PasswordPolicy.violations(password, email);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("ADMIN_PASSWORD does not meet the password policy: " + String.join("; ", problems));
        }
    }
}
