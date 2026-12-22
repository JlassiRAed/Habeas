package dev.gdprexport.export.port.out;

import dev.gdprexport.export.domain.ExportId;

public interface WriteArchivePort {

    ArchiveSession open(ExportId exportId);
}
