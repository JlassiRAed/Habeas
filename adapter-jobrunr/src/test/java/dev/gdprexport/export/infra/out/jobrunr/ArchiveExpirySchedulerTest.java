package dev.gdprexport.export.infra.out.jobrunr;

import org.jobrunr.scheduling.JobRequestScheduler;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ArchiveExpirySchedulerTest {

    @Test
    void registersTheRecurringExpiryJobWithTheConfiguredSchedule() {
        JobRequestScheduler scheduler = mock(JobRequestScheduler.class);

        new ArchiveExpiryScheduler(scheduler, "0 * * * *").register();

        verify(scheduler).scheduleRecurrently("archive-expiry", "0 * * * *", new ExpireArchivesJobRequest());
    }
}
