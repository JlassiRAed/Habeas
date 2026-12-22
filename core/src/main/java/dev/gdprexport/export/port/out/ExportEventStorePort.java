package dev.gdprexport.export.port.out;

import dev.gdprexport.export.domain.ExportEvent;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.SubjectId;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

public interface ExportEventStorePort {

    void append(ExportEvent event);

    List<ExportEvent> eventsOf(ExportId exportId);

    Stream<ExportId> exportsOf(SubjectId subject);

    Stream<ExportId> completedBefore(Instant cutoff);
}
