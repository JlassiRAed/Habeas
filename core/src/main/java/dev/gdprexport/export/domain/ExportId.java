package dev.gdprexport.export.domain;

import java.util.UUID;

public record ExportId(String value) {

    public ExportId {
        Require.text(value, "export id");
    }

    public static ExportId random() {
        return new ExportId(UUID.randomUUID().toString());
    }
}
