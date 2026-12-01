package org.javigamer.user.passwordreset;

import jakarta.validation.constraints.NotBlank;

/**
 * Datos enviados al consumir un enlace de recuperación de contraseña.
 */
public class PasswordResetForm {

    @NotBlank(message = "El token es obligatorio")
    private String token;

    @NotBlank(message = "La contrasena es obligatoria")
    private String password;

    @NotBlank(message = "Confirma la contrasena")
    private String passwordConfirmation;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getPasswordConfirmation() {
        return passwordConfirmation;
    }

    public void setPasswordConfirmation(String passwordConfirmation) {
        this.passwordConfirmation = passwordConfirmation;
    }
}
