package org.javigamer.user;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Protege direcciones de correo mediante cifrado AES-GCM y firmas HMAC-SHA256.
 * <p>
 * El cifrado permite recuperar la direccion original, mientras que el HMAC
 * proporciona una representacion estable para busquedas sin exponer el correo
 * en texto plano.
 * </p>
 */
@Component
public class EmailAddressProtector {

    private static final String ENCRYPTION_ALGORITHM = "AES/GCM/NoPadding";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_INITIALIZATION_VECTOR_LENGTH = 12;

    private final SecretKeySpec encryptionKey;
    private final SecretKeySpec hmacKey;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Crea el protector a partir de las claves Base64 configuradas por la
     * aplicacion.
     *
     * @param encodedEncryptionKey clave AES codificada en Base64 y compuesta por 32 bytes
     * @param encodedHmacKey clave HMAC-SHA256 codificada en Base64 y compuesta por 32 bytes
     * @throws IllegalStateException si alguna clave no tiene el formato o longitud requeridos
     */
    public EmailAddressProtector(
            @Value("${app.security.email-encryption-key}") String encodedEncryptionKey,
            @Value("${app.security.email-hmac-key}") String encodedHmacKey) {
        encryptionKey = new SecretKeySpec(decodeKey(encodedEncryptionKey, "cifrado"), "AES");
        hmacKey = new SecretKeySpec(decodeKey(encodedHmacKey, "HMAC"), HMAC_ALGORITHM);
    }

    /**
     * Normaliza, cifra y genera el identificador HMAC de una direccion de correo.
     *
     * @param email direccion de correo que se desea proteger
     * @return datos cifrado y hash de busqueda asociados al correo
     * @throws IllegalArgumentException si el correo esta vacio o contiene solo espacios
     * @throws IllegalStateException si no es posible cifrar o calcular el HMAC
     */
    public ProtectedEmail protect(String email) {
        String normalizedEmail = normalize(email);
        return new ProtectedEmail(encrypt(normalizedEmail), hmac(normalizedEmail));
    }

    /**
     * Recupera una direccion de correo a partir de su texto cifrado.
     *
     * @param ciphertext contenido cifrado codificado en Base64 sin relleno
     * @return direccion de correo descifrada
     * @throws IllegalStateException si el texto cifrado no es valido o no puede descifrarse
     */
    public String decrypt(String ciphertext) {
        try {
            byte[] payload = Base64.getUrlDecoder().decode(ciphertext);
            byte[] initializationVector = new byte[GCM_INITIALIZATION_VECTOR_LENGTH];
            byte[] encryptedBytes = new byte[payload.length - GCM_INITIALIZATION_VECTOR_LENGTH];
            System.arraycopy(payload, 0, initializationVector, 0, initializationVector.length);
            System.arraycopy(payload, initializationVector.length, encryptedBytes, 0, encryptedBytes.length);

            Cipher cipher = Cipher.getInstance(ENCRYPTION_ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey,
                    new GCMParameterSpec(GCM_TAG_LENGTH_BITS, initializationVector));
            return new String(cipher.doFinal(encryptedBytes), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("No se pudo descifrar el correo", exception);
        }
    }

    /**
     * Calcula el identificador HMAC normalizado de una direccion de correo.
     *
     * @param email direccion de correo que se desea representar
     * @return identificador HMAC expresado como texto hexadecimal
     * @throws IllegalArgumentException si el correo esta vacio o contiene solo espacios
     * @throws IllegalStateException si no es posible calcular el HMAC
     */
    public String hmac(String email) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(hmacKey);
            return toHex(mac.doFinal(normalize(email).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No se pudo proteger el correo", exception);
        }
    }

    /**
     * Elimina espacios externos y convierte la direccion a minusculas.
     *
     * @param email direccion de correo que se desea normalizar
     * @return direccion normalizada
     * @throws IllegalArgumentException si el correo esta vacio o contiene solo espacios
     */
    public String normalize(String email) {
        if (!StringUtils.hasText(email)) {
            throw new IllegalArgumentException("El correo es obligatorio");
        }
        return email.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Cifra una direccion con AES-GCM y devuelve el resultado en Base64 seguro
     * para URL.
     *
     * @param email direccion normalizada que se desea cifrar
     * @return vector de inicializacion y texto cifrado codificados en Base64
     * @throws IllegalStateException si no es posible realizar el cifrado
     */
    private String encrypt(String email) {
        try {
            byte[] initializationVector = new byte[GCM_INITIALIZATION_VECTOR_LENGTH];
            secureRandom.nextBytes(initializationVector);

            Cipher cipher = Cipher.getInstance(ENCRYPTION_ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey,
                    new GCMParameterSpec(GCM_TAG_LENGTH_BITS, initializationVector));
            byte[] encryptedBytes = cipher.doFinal(email.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[initializationVector.length + encryptedBytes.length];
            System.arraycopy(initializationVector, 0, payload, 0, initializationVector.length);
            System.arraycopy(encryptedBytes, 0, payload, initializationVector.length, encryptedBytes.length);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No se pudo cifrar el correo", exception);
        }
    }

    /**
     * Decodifica una clave Base64 y verifica que tenga exactamente 32 bytes.
     *
     * @param encodedKey clave codificada en Base64
     * @param keyName nombre descriptivo de la clave para el mensaje de error
     * @return bytes decodificados de la clave
     * @throws IllegalStateException si la clave no es Base64 valida o no mide 32 bytes
     */
    private byte[] decodeKey(String encodedKey, String keyName) {
        try {
            byte[] key = Base64.getDecoder().decode(encodedKey);
            if (key.length != 32) {
                throw new IllegalArgumentException();
            }
            return key;
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("La clave de " + keyName + " debe ser Base64 de 32 bytes", exception);
        }
    }

    /**
     * Convierte bytes a su representacion hexadecimal en minusculas.
     *
     * @param bytes bytes que se desean convertir
     * @return representacion hexadecimal
     */
    private String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            hex.append(String.format("%02x", value));
        }
        return hex.toString();
    }

    /**
     * Contiene los datos protegidos asociados a una direccion de correo.
     *
     * @param ciphertext direccion cifrada con AES-GCM
     * @param lookupHash identificador HMAC utilizable para realizar busquedas
     */
    public record ProtectedEmail(String ciphertext, String lookupHash) {
    }
}
