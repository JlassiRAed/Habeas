package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ArchiveSession;
import dev.gdprexport.export.port.out.ArchiveStoragePort;
import dev.gdprexport.export.port.out.WriteArchivePort;

public class ExportArchiver {

    private final WriteArchivePort archives;
    private final ArchiveStoragePort storage;

    public ExportArchiver(WriteArchivePort archives, ArchiveStoragePort storage) {
        this.archives = archives;
        this.storage = storage;
    }

    public ArchiveSession open(ExportId exportId) {
        return archives.open(exportId);
    }

    public void publish(ExportId exportId, ArchiveSession session) {
        storage.store(exportId, session.seal());
        session.release();
    }

    public void abandon(ArchiveSession session) {
        session.release();
    }
}
