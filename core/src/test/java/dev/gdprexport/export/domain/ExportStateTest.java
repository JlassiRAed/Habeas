package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.gdprexport.export.domain.Fixtures.NOW;
import static dev.gdprexport.export.domain.Fixtures.SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;

class ExportStateTest {

    private static final ExportId ID = new ExportId("export-1");
    private static final ExportEvent REQUESTED = new ExportEvent.Requested(ID, NOW, SUBJECT);

    @Test
    void justRequestedIsPending() {
        ExportState state = ExportState.replay(List.of(REQUESTED));

        assertThat(state.status()).isEqualTo(ExportStatus.PENDING);
        assertThat(state.isActive()).isTrue();
        assertThat(state.exportId()).isEqualTo(ID);
        assertThat(state.subject()).isEqualTo(SUBJECT);
    }

    @Test
    void exportedCategoryMakesItInProgress() {
        ExportState state = replayWith(exported("profile"));

        assertThat(state.status()).isEqualTo(ExportStatus.IN_PROGRESS);
        assertThat(state.hasExported("profile")).isTrue();
        assertThat(state.hasExported("orders")).isFalse();
    }

    @Test
    void failedCategoryMakesItPartiallyFailed() {
        assertThat(replayWith(exported("profile"), failed("orders")).status()).isEqualTo(ExportStatus.PARTIALLY_FAILED);
    }

    @Test
    void failureIsClearedOnceTheCategoryIsExported() {
        ExportState state = replayWith(failed("orders"), exported("orders"));

        assertThat(state.status()).isEqualTo(ExportStatus.IN_PROGRESS);
        assertThat(state.hasExhaustedRetries(1)).isFalse();
    }

    @Test
    void completedAndFailedAreFinalAndInactive() {
        ExportState completed = replayWith(new ExportEvent.Completed(ID, NOW));
        ExportState failed = replayWith(new ExportEvent.Failed(ID, NOW, "RETRIES_EXHAUSTED"));

        assertThat(completed.status()).isEqualTo(ExportStatus.COMPLETED);
        assertThat(failed.status()).isEqualTo(ExportStatus.FAILED);
        assertThat(completed.isActive()).isFalse();
        assertThat(failed.isActive()).isFalse();
    }

    @Test
    void accessingTheArchiveDoesNotChangeTheStatus() {
        ExportState state = replayWith(new ExportEvent.Completed(ID, NOW), new ExportEvent.ArchiveAccessed(ID, NOW));

        assertThat(state.status()).isEqualTo(ExportStatus.COMPLETED);
    }

    @Test
    void anExpiredArchiveMakesTheExportExpiredAndNoLongerActive() {
        ExportState state = replayWith(new ExportEvent.Completed(ID, NOW), new ExportEvent.ArchiveExpired(ID, NOW));

        assertThat(state.status()).isEqualTo(ExportStatus.EXPIRED);
        assertThat(state.isActive()).isFalse();
    }

    @Test
    void retriesAreExhaustedWhenOneCategoryFailedEnoughTimes() {
        ExportState state = replayWith(failed("orders"), failed("orders"));

        assertThat(state.hasExhaustedRetries(2)).isTrue();
        assertThat(state.hasExhaustedRetries(3)).isFalse();
    }

    @Test
    void knowsWhenEveryCategoryOfADefinitionIsExported() {
        ExportDefinition definition = Fixtures.definition("profile", "orders");

        assertThat(replayWith(exported("profile")).hasExportedAll(definition)).isFalse();
        assertThat(replayWith(exported("profile"), exported("orders")).hasExportedAll(definition)).isTrue();
    }

    private static ExportState replayWith(ExportEvent... events) {
        return ExportState.replay(java.util.stream.Stream.concat(java.util.stream.Stream.of(REQUESTED),
                java.util.Arrays.stream(events)).toList());
    }

    private static ExportEvent exported(String category) {
        return new ExportEvent.CategoryExported(ID, NOW, category);
    }

    private static ExportEvent failed(String category) {
        return new ExportEvent.CategoryFailed(ID, NOW, category, "IllegalStateException");
    }
}
