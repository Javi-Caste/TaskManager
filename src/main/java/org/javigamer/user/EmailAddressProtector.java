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

@Component
public class EmailAddressProtector {

    private static final String ENCRYPTION_ALGORITHM = "AES/GCM/NoPadding";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_INITIALIZATION_VECTOR_LENGTH = 12;

    private final SecretKeySpec encryptionKey;
    private final SecretKeySpec hmacKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailAddressProtector(
            @Value("${app.security.email-encryption-key}") String encodedEncryptionKey,
            @Value("${app.security.email-hmac-key}") String encodedHmacKey) {
        encryptionKey = new SecretKeySpec(decodeKey(encodedEncryptionKey, "cifrado"), "AES");
        hmacKey = new SecretKeySpec(decodeKey(encodedHmacKey, "HMAC"), HMAC_ALGORITHM);
    }

    public ProtectedEmail protect(String email) {
        String normalizedEmail = normalize(email);
        return new ProtectedEmail(encrypt(normalizedEmail), hmac(normalizedEmail));
    }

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

    public String hmac(String email) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(hmacKey);
            return toHex(mac.doFinal(normalize(email).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No se pudo proteger el correo", exception);
        }
    }

    public String normalize(String email) {
        if (!StringUtils.hasText(email)) {
            throw new IllegalArgumentException("El correo es obligatorio");
        }
        return email.strip().toLowerCase(Locale.ROOT);
    }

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

    private String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            hex.append(String.format("%02x", value));
        }
        return hex.toString();
    }

    public record ProtectedEmail(String ciphertext, String lookupHash) {
    }
}
