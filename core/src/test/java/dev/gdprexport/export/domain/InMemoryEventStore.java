package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ExportEventStorePort;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

final class InMemoryEventStore implements ExportEventStorePort {

    private final List<ExportEvent> events = new ArrayList<>();

    @Override
    public void append(ExportEvent event) {
        events.add(event);
    }

    @Override
    public List<ExportEvent> eventsOf(ExportId exportId) {
        return events.stream().filter(event -> event.exportId().equals(exportId)).toList();
    }

    @Override
    public Stream<ExportId> completedBefore(Instant cutoff) {
        return events.stream()
                .filter(ExportEvent.Completed.class::isInstance)
                .filter(completed -> completed.at().isBefore(cutoff))
                .map(ExportEvent::exportId)
                .filter(exportId -> events.stream().noneMatch(event ->
                        event instanceof ExportEvent.ArchiveExpired && event.exportId().equals(exportId)));
    }

    @Override
    public Stream<ExportId> exportsOf(SubjectId subject) {
        return events.stream()
                .filter(ExportEvent.Requested.class::isInstance)
                .map(ExportEvent.Requested.class::cast)
                .filter(requested -> requested.subject().equals(subject))
                .map(ExportEvent.Requested::exportId);
    }
}
