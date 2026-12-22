package dev.gdprexport.export.infra.in.config;

import java.util.Map;

public record DecryptorSettings(String name, String type, Map<String, String> settings) {

    public DecryptorSettings {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("a decryptor needs a name");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("a decryptor needs a type");
        }
        settings = Map.copyOf(settings);
    }
}
