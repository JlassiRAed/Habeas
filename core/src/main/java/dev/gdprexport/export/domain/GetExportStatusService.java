package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.in.GetExportStatusUseCase;
import dev.gdprexport.export.port.out.ExportEventStorePort;

import java.util.Optional;

public class GetExportStatusService implements GetExportStatusUseCase {

    private final ExportEventStorePort events;

    public GetExportStatusService(ExportEventStorePort events) {
        this.events = events;
    }

    @Override
    public Optional<ExportState> statusOf(ExportId exportId) {
        return Optional.of(events.eventsOf(exportId))
                .filter(history -> !history.isEmpty())
                .map(ExportState::replay);
    }
}
