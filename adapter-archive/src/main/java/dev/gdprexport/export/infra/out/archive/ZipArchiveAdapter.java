package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.port.out.ArchiveSession;
import dev.gdprexport.export.port.out.WriteArchivePort;

import java.nio.file.Path;
import java.time.Clock;

public class ZipArchiveAdapter implements WriteArchivePort {

    private final Path workDirectory;
    private final Clock clock;

    public ZipArchiveAdapter(Path workDirectory, Clock clock) {
        this.workDirectory = workDirectory;
        this.clock = clock;
    }

    @Override
    public ArchiveSession open(ExportId exportId) {
        return new StagedArchive(workDirectory.resolve(exportId.value()), clock);
    }
}
