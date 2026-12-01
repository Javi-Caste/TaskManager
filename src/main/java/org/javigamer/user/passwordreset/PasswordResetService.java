package org.javigamer.user.passwordreset;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.javigamer.user.EmailAddressProtector;
import org.javigamer.user.UserAccount;
import org.javigamer.user.UserAccountRepository;
import org.javigamer.user.mail.EmailService;
import org.javigamer.user.security.PasswordPolicy;
import org.javigamer.user.security.PasswordValidationException;
import org.javigamer.user.security.SecureTokenGenerator;
import org.javigamer.user.settings.AccountSettingsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestiona la emisión y el consumo de enlaces para restablecer contraseñas.
 *
 * <p>Solo se almacenan hashes de los tokens. El valor original existe únicamente
 * mientras se construye el enlace que se envía al usuario.</p>
 */
@Service
@Transactional
public class PasswordResetService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailAddressProtector emailAddressProtector;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final SecureTokenGenerator secureTokenGenerator;
    private final EmailService emailService;
    private final Clock clock;
    private final String baseUrl;

    public PasswordResetService(
            UserAccountRepository userAccountRepository,
            PasswordResetTokenRepository tokenRepository,
            EmailAddressProtector emailAddressProtector,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            SecureTokenGenerator secureTokenGenerator,
            EmailService emailService,
            Clock clock,
            @Value("${app.base-url}") String baseUrl) {
        this.userAccountRepository = userAccountRepository;
        this.tokenRepository = tokenRepository;
        this.emailAddressProtector = emailAddressProtector;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.secureTokenGenerator = secureTokenGenerator;
        this.emailService = emailService;
        this.clock = clock;
        this.baseUrl = baseUrl.strip().replaceAll("/+$", "");
    }

    public void requestReset(String email) {
        String emailLookupHash = emailAddressProtector.hmac(email);
        // Las cuentas pendientes o desactivadas no reciben enlaces de recuperación.
        userAccountRepository.findByEmailLookupHash(emailLookupHash)
                .filter(account -> account.isEnabled() && account.isEmailVerified())
                .ifPresent(this::issueReset);
    }

    public void resetPassword(PasswordResetForm form) {
        PasswordResetToken token = tokenRepository.findByTokenHash(secureTokenGenerator.hash(form.getToken()))
                .orElseThrow(InvalidPasswordResetTokenException::new);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!token.isUsableAt(now)) {
            throw new InvalidPasswordResetTokenException();
        }

        try {
            passwordPolicy.validate(form.getPassword(), form.getPasswordConfirmation());
        } catch (PasswordValidationException exception) {
            throw new AccountSettingsException(exception.getField(), exception.getMessage());
        }

        UserAccount account = token.getUserAccount();
        account.setPassword(passwordEncoder.encode(form.getPassword()));
        token.markUsed(now);
        // El uso correcto de un enlace también revoca cualquier enlace paralelo.
        invalidateActiveTokens(account, now);
    }

    public void invalidateActiveTokens(UserAccount account) {
        invalidateActiveTokens(account, LocalDateTime.now(clock));
    }

    private void issueReset(UserAccount account) {
        LocalDateTime now = LocalDateTime.now(clock);
        // Solo debe existir un enlace activo por cuenta.
        invalidateActiveTokens(account, now);

        String rawToken = secureTokenGenerator.generate();
        tokenRepository.save(new PasswordResetToken(account, secureTokenGenerator.hash(rawToken), now.plusMinutes(30), now));
        emailService.sendPasswordResetEmail(
                emailAddressProtector.decrypt(account.getEmailCiphertext()),
                account.getUsername(),
                baseUrl + "/reset-password?token=" + rawToken);
    }

    private void invalidateActiveTokens(UserAccount account, LocalDateTime now) {
        List<PasswordResetToken> activeTokens = tokenRepository.findAllByUserAccountAndUsedAtIsNull(account);
        activeTokens.forEach(token -> token.markUsed(now));
    }
}
