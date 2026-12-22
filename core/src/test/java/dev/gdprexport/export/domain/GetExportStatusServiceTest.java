package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import static dev.gdprexport.export.domain.Fixtures.NOW;
import static dev.gdprexport.export.domain.Fixtures.SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;

class GetExportStatusServiceTest {

    private final InMemoryEventStore events = new InMemoryEventStore();
    private final GetExportStatusService service = new GetExportStatusService(events);

    @Test
    void returnsTheStateRebuiltFromTheEvents() {
        ExportId exportId = new ExportId("export-1");
        events.append(new ExportEvent.Requested(exportId, NOW, SUBJECT));
        events.append(new ExportEvent.CategoryExported(exportId, NOW, "profile"));

        assertThat(service.statusOf(exportId)).hasValueSatisfying(state -> {
            assertThat(state.status()).isEqualTo(ExportStatus.IN_PROGRESS);
            assertThat(state.exported()).containsExactly("profile");
        });
    }

    @Test
    void returnsNothingForAnUnknownExport() {
        assertThat(service.statusOf(new ExportId("missing"))).isEmpty();
    }
}
