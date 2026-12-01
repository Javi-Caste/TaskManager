package org.javigamer.user.registration;

import jakarta.validation.constraints.NotBlank;

public class TokenForm {

    @NotBlank(message = "El token es obligatorio")
    private String token;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}
