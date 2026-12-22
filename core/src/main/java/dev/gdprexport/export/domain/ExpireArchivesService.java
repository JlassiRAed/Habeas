package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.in.ExpireArchivesUseCase;
import dev.gdprexport.export.port.out.ArchiveStoragePort;
import dev.gdprexport.export.port.out.ExportEventStorePort;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

public class ExpireArchivesService implements ExpireArchivesUseCase {

    private final ExportEventStorePort events;
    private final ArchiveStoragePort storage;
    private final Duration retention;
    private final Clock clock;

    public ExpireArchivesService(ExportEventStorePort events, ArchiveStoragePort storage, Duration retention,
                                 Clock clock) {
        if (retention.isZero() || retention.isNegative()) {
            throw new IllegalArgumentException("retention must be positive");
        }
        this.events = events;
        this.storage = storage;
        this.retention = retention;
        this.clock = clock;
    }

    @Override
    public int expire() {
        List<ExportId> due = events.completedBefore(clock.instant().minus(retention)).toList();
        long failed = due.stream().filter(exportId -> !tryExpire(exportId)).count();
        if (failed > 0) {
            throw new ExpiryIncompleteException((int) failed);
        }
        return due.size();
    }

    private boolean tryExpire(ExportId exportId) {
        try {
            storage.delete(exportId);
            events.append(new ExportEvent.ArchiveExpired(exportId, clock.instant()));
            return true;
        } catch (RuntimeException failure) {
            return false;
        }
    }
}
