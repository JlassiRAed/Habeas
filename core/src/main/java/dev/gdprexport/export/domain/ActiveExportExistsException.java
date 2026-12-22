package dev.gdprexport.export.domain;

public class ActiveExportExistsException extends RuntimeException {

    private final transient ExportId existing;

    public ActiveExportExistsException(ExportId existing) {
        super("an export is already active for this subject: " + existing.value());
        this.existing = existing;
    }

    public ExportId existing() {
        return existing;
    }
}
