package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.ArchiveStoragePort;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static dev.gdprexport.export.domain.Fixtures.CLOCK;
import static dev.gdprexport.export.domain.Fixtures.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ExpireArchivesServiceTest {

    private static final Duration RETENTION = Duration.ofDays(7);
    private static final ExportId OLD = new ExportId("old");
    private static final ExportId RECENT = new ExportId("recent");
    private static final ExportId BROKEN = new ExportId("broken");

    private final InMemoryEventStore events = new InMemoryEventStore();
    private final ArchiveStoragePort storage = mock(ArchiveStoragePort.class);
    private final ExpireArchivesService service = new ExpireArchivesService(events, storage, RETENTION, CLOCK);

    @Test
    void deletesTheArchivesCompletedLongerAgoThanTheRetentionAndRecordsIt() {
        events.append(new ExportEvent.Completed(OLD, NOW.minus(RETENTION).minusSeconds(1)));

        assertThat(service.expire()).isEqualTo(1);

        verify(storage).delete(OLD);
        assertThat(events.eventsOf(OLD)).last().isEqualTo(new ExportEvent.ArchiveExpired(OLD, NOW));
    }

    @Test
    void keepsTheArchivesStillWithinTheRetention() {
        events.append(new ExportEvent.Completed(RECENT, NOW.minus(RETENTION).plusSeconds(1)));

        assertThat(service.expire()).isZero();

        verifyNoInteractions(storage);
    }

    @Test
    void doesNotExpireTheSameArchiveTwice() {
        events.append(new ExportEvent.Completed(OLD, NOW.minus(RETENTION).minusSeconds(1)));
        service.expire();

        assertThat(service.expire()).isZero();

        verify(storage, org.mockito.Mockito.times(1)).delete(OLD);
    }

    @Test
    void keepsGoingWhenOneDeletionFailsThenReportsItSoItIsRetried() {
        Instant longAgo = NOW.minus(RETENTION).minusSeconds(1);
        events.append(new ExportEvent.Completed(BROKEN, longAgo));
        events.append(new ExportEvent.Completed(OLD, longAgo));
        doThrow(new IllegalStateException("storage down")).when(storage).delete(BROKEN);

        assertThatThrownBy(service::expire).isInstanceOf(ExpiryIncompleteException.class).hasMessageContaining("1");

        verify(storage).delete(OLD);
        assertThat(events.eventsOf(OLD)).last().isInstanceOf(ExportEvent.ArchiveExpired.class);
        assertThat(events.eventsOf(BROKEN)).noneMatch(ExportEvent.ArchiveExpired.class::isInstance);
    }

    @Test
    void doesNotRecordTheExpiryWhenTheDeletionFailed() {
        events.append(new ExportEvent.Completed(BROKEN, NOW.minus(RETENTION).minusSeconds(1)));
        doThrow(new IllegalStateException("storage down")).when(storage).delete(BROKEN);

        assertThatThrownBy(service::expire).isInstanceOf(ExpiryIncompleteException.class);

        assertThat(events.eventsOf(BROKEN)).hasSize(1);
        verify(storage, never()).delete(OLD);
    }

    @Test
    void retentionMustBePositive() {
        assertThatThrownBy(() -> new ExpireArchivesService(events, storage, Duration.ZERO, CLOCK))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
