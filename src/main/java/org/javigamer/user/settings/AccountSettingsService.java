package org.javigamer.user.settings;

import org.javigamer.user.CurrentUser;
import org.javigamer.user.EmailAddressProtector;
import org.javigamer.user.Role;
import org.javigamer.user.UserAccount;
import org.javigamer.user.UserAccountRepository;
import org.javigamer.user.passwordreset.PasswordResetService;
import org.javigamer.user.registration.RegistrationService;
import org.javigamer.user.security.PasswordPolicy;
import org.javigamer.user.security.PasswordValidationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Centraliza las modificaciones del perfil y las credenciales de una cuenta.
 *
 * <p>El correo nunca se compara ni se persiste en claro: se usa su HMAC para buscar
 * duplicados y se descifra únicamente cuando hace falta mostrarlo o enviar un mensaje.</p>
 */
@Service
@Transactional
public class AccountSettingsService {

    private final UserAccountRepository userAccountRepository;
    private final EmailAddressProtector emailAddressProtector;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final PasswordResetService passwordResetService;
    private final RegistrationService registrationService;

    public AccountSettingsService(
            UserAccountRepository userAccountRepository,
            EmailAddressProtector emailAddressProtector,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            PasswordResetService passwordResetService,
            RegistrationService registrationService) {
        this.userAccountRepository = userAccountRepository;
        this.emailAddressProtector = emailAddressProtector;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.passwordResetService = passwordResetService;
        this.registrationService = registrationService;
    }

    @Transactional(readOnly = true)
    public AccountSettings getSettings(CurrentUser currentUser) {
        UserAccount account = findAccount(currentUser);
        return new AccountSettings(
                account.getUsername(),
                emailAddressProtector.decrypt(account.getEmailCiphertext()),
                account.getRole(),
                account.isEmailVerified());
    }

    public ProfileUpdateResult updateProfile(CurrentUser currentUser, ProfileUpdateForm form) {
        UserAccount account = findAccount(currentUser);
        String username = normalizeUsername(form.getUsername());
        String emailLookupHash = emailAddressProtector.hmac(form.getEmail());

        if (!account.getUsername().equals(username)
                && userAccountRepository.findByUsername(username).isPresent()) {
            throw new AccountSettingsException("username", "El usuario ya esta registrado");
        }

        UserAccount emailOwner = userAccountRepository.findByEmailLookupHash(emailLookupHash).orElse(null);
        if (emailOwner != null && !emailOwner.getId().equals(account.getId())) {
            throw new AccountSettingsException("email", "El correo ya esta registrado");
        }

        boolean usernameChanged = !account.getUsername().equals(username);
        boolean emailChanged = !account.getEmailLookupHash().equals(emailLookupHash);
        account.setUsername(username);

        if (emailChanged) {
            // Una dirección nueva debe demostrar su control antes de volver a habilitar la cuenta.
            account.setEmailProtection(emailAddressProtector.protect(form.getEmail()));
            account.clearEmailVerification();
            account.setEnabled(false);
            registrationService.resendVerification(form.getEmail());
        }

        return new ProfileUpdateResult(usernameChanged || emailChanged, emailChanged);
    }

    public void changePassword(CurrentUser currentUser, PasswordChangeForm form) {
        UserAccount account = findAccount(currentUser);
        if (!passwordEncoder.matches(form.getCurrentPassword(), account.getPassword())) {
            throw new AccountSettingsException("currentPassword", "La contrasena actual no es correcta");
        }
        try {
            passwordPolicy.validate(form.getPassword(), form.getPasswordConfirmation());
        } catch (PasswordValidationException exception) {
            throw new AccountSettingsException(exception.getField(), exception.getMessage());
        }

        account.setPassword(passwordEncoder.encode(form.getPassword()));
        // Un enlace emitido antes del cambio no debe poder sobrescribir la contraseña nueva.
        passwordResetService.invalidateActiveTokens(account);
    }

    private UserAccount findAccount(CurrentUser currentUser) {
        return userAccountRepository.findByUsername(currentUser.username())
                .orElseThrow(() -> new AccessDeniedException("No se encontro la cuenta autenticada"));
    }

    private String normalizeUsername(String username) {
        if (!StringUtils.hasText(username)) {
            throw new AccountSettingsException("username", "El usuario es obligatorio");
        }
        return username.strip();
    }

    public record AccountSettings(String username, String email, Role role, boolean emailVerified) {
    }

    public record ProfileUpdateResult(boolean logoutRequired, boolean emailVerificationRequired) {
    }
}
