package dev.gdprexport.export.domain;

import java.time.Instant;

public sealed interface ExportEvent {

    ExportId exportId();

    Instant at();

    record Requested(ExportId exportId, Instant at, SubjectId subject) implements ExportEvent {
    }

    record CategoryExported(ExportId exportId, Instant at, String category) implements ExportEvent {
    }

    record CategoryFailed(ExportId exportId, Instant at, String category, String reason) implements ExportEvent {
    }

    record Completed(ExportId exportId, Instant at) implements ExportEvent {
    }

    record ArchiveAccessed(ExportId exportId, Instant at) implements ExportEvent {
    }

    record ArchiveExpired(ExportId exportId, Instant at) implements ExportEvent {
    }

    record Failed(ExportId exportId, Instant at, String reason) implements ExportEvent {
    }
}
