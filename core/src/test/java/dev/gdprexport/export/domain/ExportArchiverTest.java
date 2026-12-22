package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ArchiveSession;
import dev.gdprexport.export.port.out.ArchiveStoragePort;
import dev.gdprexport.export.port.out.WriteArchivePort;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExportArchiverTest {

    private static final ExportId ID = new ExportId("export-1");

    private final WriteArchivePort archives = mock(WriteArchivePort.class);
    private final ArchiveStoragePort storage = mock(ArchiveStoragePort.class);
    private final ArchiveSession session = mock(ArchiveSession.class);
    private final ExportArchiver archiver = new ExportArchiver(archives, storage);

    @Test
    void opensASessionForTheExport() {
        when(archives.open(ID)).thenReturn(session);

        assertThat(archiver.open(ID)).isSameAs(session);
    }

    @Test
    void publishStoresTheSealedArchive() {
        Path archive = Path.of("export-1.zip");
        when(session.seal()).thenReturn(archive);

        archiver.publish(ID, session);

        verify(storage).store(ID, archive);
        verify(session).release();
    }

    @Test
    void abandonReleasesTheSession() {
        archiver.abandon(session);

        verify(session).release();
    }
}
