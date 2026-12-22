package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.in.RequestExportUseCase;
import dev.gdprexport.export.port.out.ExportEventStorePort;
import dev.gdprexport.export.port.out.ScheduleExportPort;

import java.time.Clock;

public class RequestExportService implements RequestExportUseCase {

    private final ExportEventStorePort events;
    private final ScheduleExportPort scheduler;
    private final Clock clock;

    public RequestExportService(ExportEventStorePort events, ScheduleExportPort scheduler, Clock clock) {
        this.events = events;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    @Override
    public ExportId request(SubjectId subject) {
        return events.exportsOf(subject)
                .filter(this::isActive)
                .findFirst()
                .orElseGet(() -> create(subject));
    }

    private boolean isActive(ExportId exportId) {
        return ExportState.replay(events.eventsOf(exportId)).isActive();
    }

    private ExportId create(SubjectId subject) {
        ExportId exportId = ExportId.random();
        try {
            events.append(new ExportEvent.Requested(exportId, clock.instant(), subject));
        } catch (ActiveExportExistsException concurrentRequest) {
            return concurrentRequest.existing();
        }
        scheduler.schedule(exportId);
        return exportId;
    }
}
