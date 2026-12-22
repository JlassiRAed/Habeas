package dev.gdprexport.export.port.out;

import dev.gdprexport.export.domain.ExportId;

public interface ScheduleExportPort {

    void schedule(ExportId exportId);
}
