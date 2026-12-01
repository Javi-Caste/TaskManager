package org.javigamer.user.registration;

public class InvalidVerificationTokenException extends RuntimeException {

    public InvalidVerificationTokenException() {
        super("El enlace de verificacion no es valido o ya expiro");
    }
}
