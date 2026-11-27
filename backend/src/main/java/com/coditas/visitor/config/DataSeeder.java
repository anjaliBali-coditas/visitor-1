package com.coditas.visitor.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.user.Role;
import com.coditas.visitor.user.UserRepository;

/**
 * Creates one starter account per department the very first time the app runs (empty users table),
 * so the TA team can log in and create the real accounts.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    public DataSeeder(UserRepository users, PasswordEncoder encoder, AppProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.props = props;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!props.seed().enabled() || users.count() > 0) {
            return;
        }
        String hash = encoder.encode(props.seed().defaultPassword());
        users.save(new AppUser("TA Admin", "ta@company.com", hash, Role.TA, null));
        users.save(new AppUser("Front Desk", "reception@company.com", hash, Role.RECEPTION, null));
        users.save(new AppUser("Demo Interviewer", "interviewer@company.com", hash, Role.INTERVIEWER, null));
        log.warn("Seeded starter accounts ta@company.com, reception@company.com, interviewer@company.com "
                + "with the default password from app.seed.default-password. Change these passwords!");
    }
}
