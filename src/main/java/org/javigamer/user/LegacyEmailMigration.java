package org.javigamer.user;

import java.time.LocalDateTime;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(0)
public class LegacyEmailMigration implements CommandLineRunner {

    private final UserAccountRepository userAccountRepository;
    private final EmailAddressProtector emailAddressProtector;

    public LegacyEmailMigration(
            UserAccountRepository userAccountRepository,
            EmailAddressProtector emailAddressProtector) {
        this.userAccountRepository = userAccountRepository;
        this.emailAddressProtector = emailAddressProtector;
    }

    @Override
    @Transactional
    public void run(String... args) {
        LocalDateTime now = LocalDateTime.now();
        for (UserAccount account : userAccountRepository.findAllByLegacyEmailIsNotNull()) {
            account.setEmailProtection(emailAddressProtector.protect(account.getLegacyEmail()));
            account.clearLegacyEmail();
            if (!account.isEmailVerified()) {
                account.markEmailVerified(now);
            }
        }
    }
}
