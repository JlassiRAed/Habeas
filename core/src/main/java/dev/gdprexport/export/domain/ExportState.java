package dev.gdprexport.export.domain;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toUnmodifiableSet;

public record ExportState(ExportId exportId, SubjectId subject, Set<String> exported,
                          Map<String, Integer> failedAttempts, ExportStatus ended) {

    public ExportState {
        exported = Set.copyOf(exported);
        failedAttempts = Map.copyOf(failedAttempts);
    }

    public static ExportState replay(List<ExportEvent> events) {
        return events.stream().reduce(new ExportState(null, null, Set.of(), Map.of(), null),
                ExportState::apply, (earlier, later) -> later);
    }

    public ExportStatus status() {
        if (ended != null) {
            return ended;
        }
        if (hasOutstandingFailure()) {
            return ExportStatus.PARTIALLY_FAILED;
        }
        return exported.isEmpty() ? ExportStatus.PENDING : ExportStatus.IN_PROGRESS;
    }

    public boolean isActive() {
        return ended == null;
    }

    public boolean hasExported(String category) {
        return exported.contains(category);
    }

    public boolean hasExportedAll(ExportDefinition definition) {
        return exported.containsAll(definition.categoryNames());
    }

    public boolean hasExhaustedRetries(int maxAttempts) {
        return failedAttempts.entrySet().stream()
                .anyMatch(failure -> !exported.contains(failure.getKey()) && failure.getValue() >= maxAttempts);
    }

    private boolean hasOutstandingFailure() {
        return failedAttempts.keySet().stream().anyMatch(category -> !exported.contains(category));
    }

    private ExportState apply(ExportEvent event) {
        return switch (event) {
            case ExportEvent.Requested requested ->
                    new ExportState(requested.exportId(), requested.subject(), exported, failedAttempts, ended);
            case ExportEvent.CategoryExported done ->
                    new ExportState(exportId, subject, with(done.category()), failedAttempts, ended);
            case ExportEvent.CategoryFailed failure ->
                    new ExportState(exportId, subject, exported, withFailureOf(failure.category()), ended);
            case ExportEvent.Completed _ ->
                    new ExportState(exportId, subject, exported, failedAttempts, ExportStatus.COMPLETED);
            case ExportEvent.ArchiveAccessed _ -> this;
            case ExportEvent.ArchiveExpired _ ->
                    new ExportState(exportId, subject, exported, failedAttempts, ExportStatus.EXPIRED);
            case ExportEvent.Failed _ ->
                    new ExportState(exportId, subject, exported, failedAttempts, ExportStatus.FAILED);
        };
    }

    private Set<String> with(String category) {
        return Stream.concat(exported.stream(), Stream.of(category)).collect(toUnmodifiableSet());
    }

    private Map<String, Integer> withFailureOf(String category) {
        Map<String, Integer> attempts = new HashMap<>(failedAttempts);
        attempts.merge(category, 1, Integer::sum);
        return attempts;
    }
}
