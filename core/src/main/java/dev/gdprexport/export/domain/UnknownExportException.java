package dev.gdprexport.export.domain;

public class UnknownExportException extends RuntimeException {

    public UnknownExportException(ExportId exportId) {
        super("unknown export " + exportId.value());
    }
}
