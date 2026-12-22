package dev.gdprexport.export.infra.out.crypto;

import dev.gdprexport.export.domain.DecryptionException;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmDecryptorTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(UTF_8);
    private static final byte[] IV = "unique-iv-12".getBytes(UTF_8);

    private final AesGcmDecryptor decryptor = new AesGcmDecryptor("app-key", KEY);

    @Test
    void supportsOnlyItsOwnName() {
        assertThat(decryptor.supports("app-key")).isTrue();
        assertThat(decryptor.supports("other")).isFalse();
    }

    @Test
    void decryptsBase64TextMadeOfTheIvFollowedByTheCiphertext() throws GeneralSecurityException {
        String stored = Base64.getEncoder().encodeToString(encrypt(KEY, "ID-AB123456 é"));

        assertThat(decryptor.decrypt(stored)).isEqualTo("ID-AB123456 é");
    }

    @Test
    void decryptsRawBytes() throws GeneralSecurityException {
        assertThat(decryptor.decrypt(encrypt(KEY, "raw value"))).isEqualTo("raw value");
    }

    @Test
    void acceptsKeysOf16And24Bytes() throws GeneralSecurityException {
        byte[] shortKey = Arrays.copyOf(KEY, 16);
        byte[] mediumKey = Arrays.copyOf(KEY, 24);

        assertThat(new AesGcmDecryptor("k", shortKey).decrypt(encrypt(shortKey, "a"))).isEqualTo("a");
        assertThat(new AesGcmDecryptor("k", mediumKey).decrypt(encrypt(mediumKey, "b"))).isEqualTo("b");
    }

    @Test
    void refusesAKeyOfAnInvalidLength() {
        assertThatThrownBy(() -> new AesGcmDecryptor("k", new byte[10]))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("16, 24 or 32");
    }

    @Test
    void failsWithoutRevealingTheValueWhenTheKeyIsWrong() throws GeneralSecurityException {
        byte[] otherKey = "ffffffffffffffffffffffffffffffff".getBytes(UTF_8);
        String stored = Base64.getEncoder().encodeToString(encrypt(otherKey, "secret-ssn"));

        assertThatThrownBy(() -> decryptor.decrypt(stored))
                .isInstanceOf(DecryptionException.class)
                .hasMessageContaining("app-key")
                .hasMessageContaining("wrong key or altered data")
                .hasMessageNotContaining("secret-ssn").hasMessageNotContaining(stored);
    }

    @Test
    void failsWhenTheDataWasAltered() throws GeneralSecurityException {
        byte[] altered = encrypt(KEY, "value");
        altered[altered.length - 1] ^= 1;

        assertThatThrownBy(() -> decryptor.decrypt(altered)).isInstanceOf(DecryptionException.class);
    }

    @Test
    void failsOnAValueTooShortToBeEncryptedData() {
        assertThatThrownBy(() -> decryptor.decrypt("c2hvcnQ="))
                .isInstanceOf(DecryptionException.class).hasMessageContaining("too short");
    }

    @Test
    void failsOnTextThatIsNotBase64() {
        assertThatThrownBy(() -> decryptor.decrypt("not base64 !!"))
                .isInstanceOf(DecryptionException.class).hasMessageContaining("Base64");
    }

    @Test
    void failsOnAnUnsupportedValueType() {
        assertThatThrownBy(() -> decryptor.decrypt(42))
                .isInstanceOf(DecryptionException.class).hasMessageContaining("Integer");
    }

    private static byte[] encrypt(byte[] key, String plain) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, IV));
        byte[] encrypted = cipher.doFinal(plain.getBytes(UTF_8));
        byte[] message = Arrays.copyOf(IV, IV.length + encrypted.length);
        System.arraycopy(encrypted, 0, message, IV.length, encrypted.length);
        return message;
    }
}
