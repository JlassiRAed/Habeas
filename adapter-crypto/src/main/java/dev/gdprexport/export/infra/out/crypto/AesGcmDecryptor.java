package dev.gdprexport.export.infra.out.crypto;

import dev.gdprexport.export.domain.DecryptionException;
import dev.gdprexport.export.port.out.DecryptValuePort;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;

import static java.nio.charset.StandardCharsets.UTF_8;

public class AesGcmDecryptor implements DecryptValuePort {

    private static final Set<Integer> KEY_BYTES = Set.of(16, 24, 32);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int TAG_BYTES = TAG_BITS / 8;

    private final String name;
    private final SecretKeySpec key;

    public AesGcmDecryptor(String name, byte[] key) {
        if (!KEY_BYTES.contains(key.length)) {
            throw new IllegalArgumentException("an AES key must have 16, 24 or 32 bytes");
        }
        this.name = name;
        this.key = new SecretKeySpec(key, "AES");
    }

    @Override
    public boolean supports(String decryptor) {
        return name.equals(decryptor);
    }

    @Override
    public Object decrypt(Object value) {
        byte[] message = bytesOf(value);
        if (message.length < IV_BYTES + TAG_BYTES) {
            throw new DecryptionException(name, "the value is too short to be AES-GCM data");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, message, 0, IV_BYTES));
            return new String(cipher.doFinal(Arrays.copyOfRange(message, IV_BYTES, message.length)), UTF_8);
        } catch (AEADBadTagException failure) {
            throw new DecryptionException(name, "wrong key or altered data");
        } catch (GeneralSecurityException failure) {
            throw new DecryptionException(name, "decryption failed", failure);
        }
    }

    private byte[] bytesOf(Object value) {
        return switch (value) {
            case byte[] raw -> raw;
            case String text -> base64(text);
            default -> throw new DecryptionException(name, "unsupported value type " + value.getClass().getSimpleName());
        };
    }

    private byte[] base64(String text) {
        try {
            return Base64.getDecoder().decode(text);
        } catch (IllegalArgumentException failure) {
            throw new DecryptionException(name, "the value is not valid Base64");
        }
    }
}
