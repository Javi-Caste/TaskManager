package org.javigamer.user;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional
public class RegistrationService {

    private static final int TOKEN_LENGTH_BYTES = 32;

    private final UserAccountRepository userAccountRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final EmailAddressProtector emailAddressProtector;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final Clock clock;
    private final String baseUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public RegistrationService(
            UserAccountRepository userAccountRepository,
            EmailVerificationTokenRepository tokenRepository,
            EmailAddressProtector emailAddressProtector,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            Clock clock,
            @Value("${app.base-url}") String baseUrl) {
        this.userAccountRepository = userAccountRepository;
        this.tokenRepository = tokenRepository;
        this.emailAddressProtector = emailAddressProtector;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.clock = clock;
        this.baseUrl = baseUrl.strip().replaceAll("/+$", "");
    }

    public RegistrationResult register(RegistrationForm form) {
        String username = normalizeUsername(form.getUsername());
        String normalizedEmail = emailAddressProtector.normalize(form.getEmail());
        validatePassword(form.getPassword(), form.getPasswordConfirmation());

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
        EmailVerificationToken token = tokenRepository.findByTokenHash(hashToken(rawToken))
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

        String rawToken = randomToken();
        tokenRepository.save(new EmailVerificationToken(account, hashToken(rawToken), now.plusHours(24), now));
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

    private void validatePassword(String password, String passwordConfirmation) {
        if (!StringUtils.hasText(password)) {
            throw new RegistrationException("password", "La contrasena es obligatoria");
        }
        if (!password.equals(passwordConfirmation)) {
            throw new RegistrationException("passwordConfirmation", "Las contrasenas no coinciden");
        }
        if (password.length() < 12
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*[a-z].*")
                || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            throw new RegistrationException("password",
                    "La contrasena debe tener 12 caracteres, mayuscula, minuscula, numero y simbolo");
        }
    }

    private String randomToken() {
        byte[] tokenBytes = new byte[TOKEN_LENGTH_BYTES];
        secureRandom.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private String hashToken(String rawToken) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no esta disponible", exception);
        }
    }

    public enum RegistrationResult {
        VERIFICATION_SENT
    }
}
