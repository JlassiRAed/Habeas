package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ExportEventStorePort;
import dev.gdprexport.export.port.out.ScheduleExportPort;
import org.junit.jupiter.api.Test;

import static dev.gdprexport.export.domain.Fixtures.CLOCK;
import static dev.gdprexport.export.domain.Fixtures.NOW;
import static dev.gdprexport.export.domain.Fixtures.SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class RequestExportServiceTest {

    private final InMemoryEventStore events = new InMemoryEventStore();
    private final ScheduleExportPort scheduler = mock(ScheduleExportPort.class);
    private final RequestExportService service = new RequestExportService(events, scheduler, CLOCK);

    @Test
    void recordsTheRequestAndSchedulesTheJob() {
        ExportId exportId = service.request(SUBJECT);

        assertThat(events.eventsOf(exportId)).containsExactly(new ExportEvent.Requested(exportId, NOW, SUBJECT));
        verify(scheduler).schedule(exportId);
    }

    @Test
    void returnsTheActiveExportInsteadOfCreatingASecondOne() {
        ExportId first = service.request(SUBJECT);
        ExportId second = service.request(SUBJECT);

        assertThat(second).isEqualTo(first);
        verify(scheduler, times(1)).schedule(first);
    }

    @Test
    void createsANewExportOnceThePreviousOneEnded() {
        ExportId first = service.request(SUBJECT);
        events.append(new ExportEvent.Completed(first, NOW));

        assertThat(service.request(SUBJECT)).isNotEqualTo(first);
    }

    @Test
    void returnsTheExportCreatedByAConcurrentRequestAndSchedulesNothing() {
        ExportId concurrent = new ExportId("created-meanwhile");
        ExportEventStorePort racing = mock(ExportEventStorePort.class);
        doThrow(new ActiveExportExistsException(concurrent)).when(racing).append(any());
        when(racing.exportsOf(SUBJECT)).thenReturn(Stream.empty());

        ExportId result = new RequestExportService(racing, scheduler, CLOCK).request(SUBJECT);

        assertThat(result).isEqualTo(concurrent);
        verify(scheduler, never()).schedule(any());
    }

    @Test
    void differentSubjectsGetDifferentExports() {
        assertThat(service.request(SUBJECT)).isNotEqualTo(service.request(new SubjectId("user-2")));
    }
}
