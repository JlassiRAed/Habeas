package dev.gdprexport.export.port.in;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.SubjectId;

public interface RequestExportUseCase {

    ExportId request(SubjectId subject);
}
