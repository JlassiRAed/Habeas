package dev.gdprexport.app;

import dev.gdprexport.export.infra.in.config.DecryptorSettings;
import dev.gdprexport.export.infra.out.crypto.AesGcmDecryptor;
import dev.gdprexport.export.port.out.DecryptValuePort;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class DecryptorFactory {

    private static final Map<String, Function<DecryptorSettings, DecryptValuePort>> BUILDERS =
            Map.of("aes-gcm", DecryptorFactory::aesGcm);

    public List<DecryptValuePort> create(List<DecryptorSettings> decryptors) {
        return decryptors.stream().map(DecryptorFactory::decryptorFor).toList();
    }

    private static DecryptValuePort decryptorFor(DecryptorSettings decryptor) {
        Function<DecryptorSettings, DecryptValuePort> builder = BUILDERS.get(decryptor.type());
        if (builder == null) {
            throw new UnsupportedTypeException("decryptor", decryptor.name(), decryptor.type(), BUILDERS.keySet());
        }
        return builder.apply(decryptor);
    }

    private static DecryptValuePort aesGcm(DecryptorSettings decryptor) {
        String key = decryptor.settings().get("key");
        if (key == null) {
            throw new IllegalArgumentException("decryptor '" + decryptor.name() + "' needs the setting 'key'");
        }
        try {
            return new AesGcmDecryptor(decryptor.name(), Base64.getDecoder().decode(key));
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException("decryptor '" + decryptor.name()
                    + "': the key must be 16, 24 or 32 bytes encoded in Base64");
        }
    }
}
