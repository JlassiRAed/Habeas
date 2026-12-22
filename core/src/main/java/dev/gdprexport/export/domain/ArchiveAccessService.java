package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.in.CreateDownloadLinkUseCase;
import dev.gdprexport.export.port.in.DownloadArchiveUseCase;
import dev.gdprexport.export.port.out.ArchiveStoragePort;
import dev.gdprexport.export.port.out.ExportEventStorePort;

import java.io.InputStream;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

public class ArchiveAccessService implements DownloadArchiveUseCase, CreateDownloadLinkUseCase {

    private final ExportEventStorePort events;
    private final ArchiveStoragePort storage;
    private final Duration linkValidity;
    private final Clock clock;

    public ArchiveAccessService(ExportEventStorePort events, ArchiveStoragePort storage, Duration linkValidity,
                                Clock clock) {
        if (linkValidity.isZero() || linkValidity.isNegative()) {
            throw new IllegalArgumentException("link validity must be positive");
        }
        this.events = events;
        this.storage = storage;
        this.linkValidity = linkValidity;
        this.clock = clock;
    }

    @Override
    public InputStream download(ExportId exportId) {
        requireCompleted(exportId);
        InputStream archive = storage.open(exportId);
        recordAccess(exportId);
        return archive;
    }

    @Override
    public DownloadLink createLink(ExportId exportId) {
        requireCompleted(exportId);
        URI url = storage.temporaryLink(exportId, linkValidity);
        recordAccess(exportId);
        return new DownloadLink(url, clock.instant().plus(linkValidity));
    }

    private void requireCompleted(ExportId exportId) {
        List<ExportEvent> history = events.eventsOf(exportId);
        if (history.isEmpty()) {
            throw new UnknownExportException(exportId);
        }
        ExportStatus status = ExportState.replay(history).status();
        if (status == ExportStatus.EXPIRED) {
            throw new ArchiveNotFoundException(exportId);
        }
        if (status != ExportStatus.COMPLETED) {
            throw new ArchiveNotReadyException(exportId);
        }
    }

    private void recordAccess(ExportId exportId) {
        events.append(new ExportEvent.ArchiveAccessed(exportId, clock.instant()));
    }
}
