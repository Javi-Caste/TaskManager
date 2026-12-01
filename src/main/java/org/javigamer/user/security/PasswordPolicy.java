package org.javigamer.user.security;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Reglas compartidas para toda contraseña creada o modificada en la aplicación.
 */
@Component
public class PasswordPolicy {

    public void validate(String password, String passwordConfirmation) {
        if (!StringUtils.hasText(password)) {
            throw new PasswordValidationException("password", "La contrasena es obligatoria");
        }
        if (!password.equals(passwordConfirmation)) {
            throw new PasswordValidationException("passwordConfirmation", "Las contrasenas no coinciden");
        }
        if (password.length() < 12
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*[a-z].*")
                || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            throw new PasswordValidationException("password",
                    "La contrasena debe tener 12 caracteres, mayuscula, minuscula, numero y simbolo");
        }
    }
}
