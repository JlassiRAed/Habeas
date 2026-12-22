package dev.gdprexport.export.domain;

import java.util.Objects;

public record BinaryFile(String fileName, FileContent content) {

    public BinaryFile {
        Require.text(fileName, "file name");
        Objects.requireNonNull(content, "file content must not be null");
    }
}
