package dev.gdprexport.export.domain;

public class ArchiveNotReadyException extends RuntimeException {

    public ArchiveNotReadyException(ExportId exportId) {
        super("export " + exportId.value() + " has no archive to download yet");
    }
}
