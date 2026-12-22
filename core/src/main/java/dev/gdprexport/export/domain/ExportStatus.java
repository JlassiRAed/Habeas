package dev.gdprexport.export.domain;

public enum ExportStatus {
    PENDING,
    IN_PROGRESS,
    PARTIALLY_FAILED,
    COMPLETED,
    FAILED,
    EXPIRED
}
