package dev.gdprexport.export.domain;

public class ExportIncompleteException extends RuntimeException {

    public ExportIncompleteException(ExportId exportId) {
        super("export " + exportId.value() + " still has categories to export");
    }
}
