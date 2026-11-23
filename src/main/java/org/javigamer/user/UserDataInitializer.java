package org.javigamer.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class UserDataInitializer implements CommandLineRunner {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailAddressProtector emailAddressProtector;

    public UserDataInitializer(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            EmailAddressProtector emailAddressProtector) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailAddressProtector = emailAddressProtector;
    }

    @Override
    public void run(String... args) {
        createUserIfMissing("admin", "admin@local.track", "admin123", Role.ADMIN);
        createUserIfMissing("javi", "javi@local.track", "password", Role.USER);
        createUserIfMissing("alex", "alex@local.track", "password", Role.USER);
    }

    private void createUserIfMissing(String username, String email, String password, Role role) {
        if (!userAccountRepository.existsByUsername(username)) {
            UserAccount user = new UserAccount(
                    username,
                    emailAddressProtector.protect(email),
                    passwordEncoder.encode(password),
                    role);
            user.markEmailVerified(java.time.LocalDateTime.now());
            userAccountRepository.save(user);
        }
    }
}
