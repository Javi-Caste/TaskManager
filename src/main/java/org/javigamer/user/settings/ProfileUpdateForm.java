package org.javigamer.user.settings;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos editables del perfil. El correo se procesa como información sensible
 * antes de persistirse.
 */
public class ProfileUpdateForm {

    @NotBlank(message = "El usuario es obligatorio")
    @Size(max = 80, message = "El usuario no puede superar 80 caracteres")
    private String username;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no es valido")
    @Size(max = 254, message = "El correo no puede superar 254 caracteres")
    private String email;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
