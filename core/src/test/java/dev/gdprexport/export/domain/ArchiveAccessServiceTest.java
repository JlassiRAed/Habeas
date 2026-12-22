package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ArchiveStoragePort;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;

import static dev.gdprexport.export.domain.Fixtures.CLOCK;
import static dev.gdprexport.export.domain.Fixtures.NOW;
import static dev.gdprexport.export.domain.Fixtures.SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ArchiveAccessServiceTest {

    private static final ExportId ID = new ExportId("export-1");
    private static final Duration VALIDITY = Duration.ofHours(1);

    private final InMemoryEventStore events = new InMemoryEventStore();
    private final ArchiveStoragePort storage = mock(ArchiveStoragePort.class);
    private final ArchiveAccessService service = new ArchiveAccessService(events, storage, VALIDITY, CLOCK);

    @Test
    void downloadsTheArchiveOfACompletedExportAndRecordsTheAccess() {
        completeExport();
        InputStream archive = new ByteArrayInputStream(new byte[]{1});
        when(storage.open(ID)).thenReturn(archive);

        assertThat(service.download(ID)).isSameAs(archive);
        assertThat(events.eventsOf(ID)).last().isEqualTo(new ExportEvent.ArchiveAccessed(ID, NOW));
    }

    @Test
    void createsALinkThatExpiresAfterTheConfiguredValidity() {
        completeExport();
        URI url = URI.create("https://storage.example/export.zip?sig=abc");
        when(storage.temporaryLink(ID, VALIDITY)).thenReturn(url);

        DownloadLink link = service.createLink(ID);

        assertThat(link).isEqualTo(new DownloadLink(url, NOW.plus(VALIDITY)));
        assertThat(events.eventsOf(ID)).last().isEqualTo(new ExportEvent.ArchiveAccessed(ID, NOW));
    }

    @Test
    void refusesAnExportThatIsNotCompletedYet() {
        events.append(new ExportEvent.Requested(ID, NOW, SUBJECT));

        assertThatThrownBy(() -> service.download(ID)).isInstanceOf(ArchiveNotReadyException.class);
        assertThatThrownBy(() -> service.createLink(ID)).isInstanceOf(ArchiveNotReadyException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void anExpiredArchiveIsReportedAsGoneWithoutTouchingTheStorage() {
        completeExport();
        events.append(new ExportEvent.ArchiveExpired(ID, NOW));

        assertThatThrownBy(() -> service.download(ID)).isInstanceOf(ArchiveNotFoundException.class);
        assertThatThrownBy(() -> service.createLink(ID)).isInstanceOf(ArchiveNotFoundException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void refusesAnUnknownExport() {
        assertThatThrownBy(() -> service.download(ID)).isInstanceOf(UnknownExportException.class);
        assertThatThrownBy(() -> service.createLink(ID)).isInstanceOf(UnknownExportException.class);
    }

    @Test
    void recordsNoAccessWhenTheArchiveIsGone() {
        completeExport();
        when(storage.open(ID)).thenThrow(new ArchiveNotFoundException(ID));

        assertThatThrownBy(() -> service.download(ID)).isInstanceOf(ArchiveNotFoundException.class);
        assertThat(events.eventsOf(ID)).noneMatch(ExportEvent.ArchiveAccessed.class::isInstance);
    }

    @Test
    void linkValidityMustBePositive() {
        assertThatThrownBy(() -> new ArchiveAccessService(events, storage, Duration.ZERO, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void completeExport() {
        events.append(new ExportEvent.Requested(ID, NOW, SUBJECT));
        events.append(new ExportEvent.Completed(ID, NOW));
    }
}
