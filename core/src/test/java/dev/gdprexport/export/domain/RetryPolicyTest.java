package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.gdprexport.export.domain.Fixtures.NOW;
import static dev.gdprexport.export.domain.Fixtures.SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetryPolicyTest {

    private static final ExportId ID = new ExportId("export-1");

    @Test
    void atLeastOneAttemptIsRequired() {
        assertThatThrownBy(() -> new RetryPolicy(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void isExhaustedOnceACategoryFailedMaxAttemptsTimes() {
        ExportState state = ExportState.replay(List.of(
                new ExportEvent.Requested(ID, NOW, SUBJECT),
                new ExportEvent.CategoryFailed(ID, NOW, "orders", "IllegalStateException"),
                new ExportEvent.CategoryFailed(ID, NOW, "orders", "IllegalStateException")));

        assertThat(new RetryPolicy(2).isExhaustedBy(state)).isTrue();
        assertThat(new RetryPolicy(3).isExhaustedBy(state)).isFalse();
    }
}
