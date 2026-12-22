package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ArchiveSession;
import dev.gdprexport.export.port.out.ArchiveStoragePort;
import dev.gdprexport.export.port.out.FetchDatasetPort;
import dev.gdprexport.export.port.out.WriteArchivePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static dev.gdprexport.export.domain.Fixtures.CLOCK;
import static dev.gdprexport.export.domain.Fixtures.NOW;
import static dev.gdprexport.export.domain.Fixtures.SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RunExportServiceTest {

    private static final ExportId ID = new ExportId("export-1");
    private static final Path ARCHIVE = Path.of("export-1.zip");

    private final InMemoryEventStore events = new InMemoryEventStore();
    private final FetchDatasetPort fetcher = mock(FetchDatasetPort.class);
    private final WriteArchivePort archives = mock(WriteArchivePort.class);
    private final ArchiveSession session = mock(ArchiveSession.class);
    private final ArchiveStoragePort storage = mock(ArchiveStoragePort.class);
    private final ExportDefinition definition = Fixtures.definition("profile", "orders");
    private final RunExportService service = serviceWith(2);

    @BeforeEach
    void requestExport() {
        events.append(new ExportEvent.Requested(ID, NOW, SUBJECT));
        when(fetcher.supports("db")).thenReturn(true);
        when(archives.open(ID)).thenReturn(session);
        when(session.seal()).thenReturn(ARCHIVE);
        returnsRows("profile");
        returnsRows("orders");
    }

    @Test
    void exportsEveryCategoryStoresTheArchiveAndCompletes() {
        service.run(ID);

        verify(session, times(2)).write(any(), any());
        verify(storage).store(ID, ARCHIVE);
        assertThat(statusOf(ID)).isEqualTo(ExportStatus.COMPLETED);
    }

    @Test
    void failingCategoryKeepsTheOthersAndAsksForARetry() {
        failsFetching("orders", new IllegalStateException("jdbc:postgresql://secret-host"));

        assertThatThrownBy(() -> service.run(ID)).isInstanceOf(ExportIncompleteException.class);

        ExportState state = ExportState.replay(events.eventsOf(ID));
        assertThat(state.status()).isEqualTo(ExportStatus.PARTIALLY_FAILED);
        assertThat(state.exported()).containsExactly("profile");
        verify(storage, never()).store(any(), any());
    }

    @Test
    void failureReasonOnlyNamesTheExceptionType() {
        failsFetching("orders", new IllegalStateException("jdbc:postgresql://secret-host"));

        assertThatThrownBy(() -> service.run(ID)).isInstanceOf(ExportIncompleteException.class);

        assertThat(events.eventsOf(ID)).filteredOn(ExportEvent.CategoryFailed.class::isInstance)
                .singleElement()
                .isEqualTo(new ExportEvent.CategoryFailed(ID, NOW, "orders", "IllegalStateException"));
    }

    @Test
    void retryOnlyExportsTheCategoriesThatFailed() {
        failsFetching("orders", new IllegalStateException());
        assertThatThrownBy(() -> service.run(ID)).isInstanceOf(ExportIncompleteException.class);
        returnsRows("orders");

        service.run(ID);

        verify(session, times(1)).write(eq(Fixtures.category("profile")), any());
        verify(session, times(1)).write(eq(Fixtures.category("orders")), any());
        verify(storage).store(ID, ARCHIVE);
        assertThat(statusOf(ID)).isEqualTo(ExportStatus.COMPLETED);
    }

    @Test
    void failsAndReleasesTheArchiveOnceRetriesAreExhausted() {
        failsFetching("orders", new IllegalStateException());
        assertThatThrownBy(() -> service.run(ID)).isInstanceOf(ExportIncompleteException.class);

        service.run(ID);

        verify(session).release();
        verify(storage, never()).store(any(), any());
        assertThat(statusOf(ID)).isEqualTo(ExportStatus.FAILED);
    }

    @Test
    void endedExportIsLeftUntouched() {
        events.append(new ExportEvent.Completed(ID, NOW));

        service.run(ID);

        verifyNoInteractions(archives, storage, fetcher);
    }

    @Test
    void unknownExportIsRejected() {
        assertThatThrownBy(() -> service.run(new ExportId("missing"))).isInstanceOf(UnknownExportException.class);
    }

    @Test
    void atLeastOneAttemptIsRequired() {
        assertThatThrownBy(() -> serviceWith(0)).isInstanceOf(IllegalArgumentException.class);
    }

    private RunExportService serviceWith(int maxAttempts) {
        return new RunExportService(events, new DatasetExtractor(List.of(fetcher), List.of()),
                new ExportArchiver(archives, storage), definition, new RetryPolicy(maxAttempts), CLOCK);
    }

    private void returnsRows(String dataset) {
        doAnswer(call -> Stream.of(Fixtures.row("field", "value")))
                .when(fetcher).fetch(Fixtures.dataset(dataset), SUBJECT.value());
    }

    private void failsFetching(String dataset, RuntimeException failure) {
        doThrow(failure).when(fetcher).fetch(Fixtures.dataset(dataset), SUBJECT.value());
    }

    private ExportStatus statusOf(ExportId exportId) {
        return ExportState.replay(events.eventsOf(exportId)).status();
    }
}
