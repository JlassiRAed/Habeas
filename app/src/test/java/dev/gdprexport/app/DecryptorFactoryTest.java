package dev.gdprexport.app;

import dev.gdprexport.export.infra.in.config.DecryptorSettings;
import dev.gdprexport.export.infra.out.crypto.AesGcmDecryptor;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DecryptorFactoryTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    private final DecryptorFactory factory = new DecryptorFactory();

    @Test
    void createsAnAesGcmDecryptorWithTheConfiguredName() {
        var decryptors = factory.create(List.of(new DecryptorSettings("app-key", "aes-gcm", Map.of("key", KEY))));

        assertThat(decryptors).singleElement().isInstanceOf(AesGcmDecryptor.class);
        assertThat(decryptors.getFirst().supports("app-key")).isTrue();
    }

    @Test
    void rejectsAnUnsupportedType() {
        var rot13 = new DecryptorSettings("legacy", "rot13", Map.of());

        assertThatThrownBy(() -> factory.create(List.of(rot13)))
                .isInstanceOf(UnsupportedTypeException.class).hasMessageContaining("aes-gcm");
    }

    @Test
    void rejectsAMissingKey() {
        var noKey = new DecryptorSettings("app-key", "aes-gcm", Map.of());

        assertThatThrownBy(() -> factory.create(List.of(noKey)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'key'");
    }

    @Test
    void rejectsAKeyThatIsNotValidBase64OrHasTheWrongLengthWithoutPrintingIt() {
        var wrongLength = new DecryptorSettings("app-key", "aes-gcm", Map.of("key", "c2VjcmV0"));
        var notBase64 = new DecryptorSettings("app-key", "aes-gcm", Map.of("key", "%%not-base64%%"));

        assertThatThrownBy(() -> factory.create(List.of(wrongLength)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageNotContaining("c2VjcmV0");
        assertThatThrownBy(() -> factory.create(List.of(notBase64)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageNotContaining("%%not-base64%%");
    }
}
