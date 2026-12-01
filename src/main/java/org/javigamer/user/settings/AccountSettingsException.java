package org.javigamer.user.settings;

/**
 * Error de negocio asociado a un campo concreto de Configuración.
 */
public class AccountSettingsException extends RuntimeException {

    private final String field;

    public AccountSettingsException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
