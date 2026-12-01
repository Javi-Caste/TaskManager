package org.javigamer.user.security;

/**
 * Error de política de contraseña asociado al campo que debe mostrarse en el formulario.
 */
public class PasswordValidationException extends RuntimeException {

    private final String field;

    public PasswordValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
