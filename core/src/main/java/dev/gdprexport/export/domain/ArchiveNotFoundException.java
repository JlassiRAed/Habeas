package dev.gdprexport.export.domain;

public class ArchiveNotFoundException extends RuntimeException {

    public ArchiveNotFoundException(ExportId exportId) {
        super("no archive stored for export " + exportId.value());
    }
}
