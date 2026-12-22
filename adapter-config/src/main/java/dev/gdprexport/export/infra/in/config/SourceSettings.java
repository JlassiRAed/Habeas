package dev.gdprexport.export.infra.in.config;

import java.util.Map;

public record SourceSettings(String name, String type, Map<String, String> connection) {

    public SourceSettings {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("a source needs a name");
        }
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("a source needs a type");
        }
        connection = Map.copyOf(connection);
    }
}
