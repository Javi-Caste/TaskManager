package org.javigamer.user.settings;

import jakarta.validation.constraints.NotBlank;

/**
 * Datos requeridos para que una sesión autenticada cambie su propia contraseña.
 */
public class PasswordChangeForm {

    @NotBlank(message = "La contrasena actual es obligatoria")
    private String currentPassword;

    @NotBlank(message = "La contrasena nueva es obligatoria")
    private String password;

    @NotBlank(message = "Confirma la contrasena nueva")
    private String passwordConfirmation;

    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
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
