package dev.gdprexport.export.port.in;

import dev.gdprexport.export.domain.ExportId;

public interface RunExportUseCase {

    void run(ExportId exportId);
}
