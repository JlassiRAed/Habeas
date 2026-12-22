package dev.gdprexport.export.port.in;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.ExportState;

import java.util.Optional;

public interface GetExportStatusUseCase {

    Optional<ExportState> statusOf(ExportId exportId);
}
