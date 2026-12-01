package org.javigamer.user.registration;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.javigamer.user.EmailAddressProtector;
import org.javigamer.user.Role;
import org.javigamer.user.UserAccount;
import org.javigamer.user.UserAccountRepository;
import org.javigamer.user.mail.EmailService;
import org.javigamer.user.security.PasswordPolicy;
import org.javigamer.user.security.PasswordValidationException;
import org.javigamer.user.security.SecureTokenGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional
public class RegistrationService {

    private final UserAccountRepository userAccountRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final EmailAddressProtector emailAddressProtector;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordPolicy passwordPolicy;
    private final SecureTokenGenerator secureTokenGenerator;
    private final Clock clock;
    private final String baseUrl;

    public RegistrationService(
            UserAccountRepository userAccountRepository,
            EmailVerificationTokenRepository tokenRepository,
            EmailAddressProtector emailAddressProtector,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            PasswordPolicy passwordPolicy,
            SecureTokenGenerator secureTokenGenerator,
            Clock clock,
            @Value("${app.base-url}") String baseUrl) {
        this.userAccountRepository = userAccountRepository;
        this.tokenRepository = tokenRepository;
        this.emailAddressProtector = emailAddressProtector;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.passwordPolicy = passwordPolicy;
        this.secureTokenGenerator = secureTokenGenerator;
        this.clock = clock;
        this.baseUrl = baseUrl.strip().replaceAll("/+$", "");
    }

    public RegistrationResult register(RegistrationForm form) {
        String username = normalizeUsername(form.getUsername());
        String normalizedEmail = emailAddressProtector.normalize(form.getEmail());
        try {
            passwordPolicy.validate(form.getPassword(), form.getPasswordConfirmation());
        } catch (PasswordValidationException exception) {
            throw new RegistrationException(exception.getField(), exception.getMessage());
        }

        String emailLookupHash = emailAddressProtector.hmac(normalizedEmail);
        UserAccount accountWithUsername = userAccountRepository.findByUsername(username).orElse(null);
        UserAccount accountWithEmail = userAccountRepository.findByEmailLookupHash(emailLookupHash).orElse(null);

        if (accountWithUsername != null && accountWithUsername != accountWithEmail) {
            throw new RegistrationException("username", "El usuario ya esta registrado");
        }
        if (accountWithEmail != null) {
            if (accountWithEmail.isEmailVerified()) {
                throw new RegistrationException("email", "El correo ya esta registrado");
            }
            issueVerification(accountWithEmail);
            return RegistrationResult.VERIFICATION_SENT;
        }
        if (accountWithUsername != null) {
            throw new RegistrationException("username", "El usuario ya esta registrado");
        }

        UserAccount account = new UserAccount(
                username,
                emailAddressProtector.protect(normalizedEmail),
                passwordEncoder.encode(form.getPassword()),
                Role.USER);
        account.setEnabled(false);
        userAccountRepository.save(account);
        issueVerification(account);
        return RegistrationResult.VERIFICATION_SENT;
    }

    public void resendVerification(String email) {
        String emailLookupHash = emailAddressProtector.hmac(email);
        userAccountRepository.findByEmailLookupHash(emailLookupHash)
                .filter(account -> !account.isEmailVerified())
                .ifPresent(this::issueVerification);
    }

    public void verifyEmail(String rawToken) {
        EmailVerificationToken token = tokenRepository.findByTokenHash(secureTokenGenerator.hash(rawToken))
                .orElseThrow(InvalidVerificationTokenException::new);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!token.isUsableAt(now)) {
            throw new InvalidVerificationTokenException();
        }

        token.markUsed(now);
        UserAccount account = token.getUserAccount();
        account.markEmailVerified(now);
        account.setEnabled(true);
    }

    private void issueVerification(UserAccount account) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<EmailVerificationToken> activeTokens = tokenRepository.findAllByUserAccountAndUsedAtIsNull(account);
        activeTokens.forEach(token -> token.markUsed(now));

        String rawToken = secureTokenGenerator.generate();
        tokenRepository.save(new EmailVerificationToken(account, secureTokenGenerator.hash(rawToken), now.plusHours(24), now));
        String recipientEmail = emailAddressProtector.decrypt(account.getEmailCiphertext());
        emailService.sendVerificationEmail(recipientEmail, account.getUsername(),
                baseUrl + "/verify-email?token=" + rawToken);
    }

    private String normalizeUsername(String username) {
        if (!StringUtils.hasText(username)) {
            throw new RegistrationException("username", "El usuario es obligatorio");
        }
        return username.strip();
    }


    public enum RegistrationResult {
        VERIFICATION_SENT
    }
}
