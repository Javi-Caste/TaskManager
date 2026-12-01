package org.javigamer.user.passwordreset;

/**
 * Indica que un token de recuperación no existe, ya se usó o venció.
 */
public class InvalidPasswordResetTokenException extends RuntimeException {

    public InvalidPasswordResetTokenException() {
        super("El enlace para restablecer la contrasena no es valido o ya expiro");
    }
}
