package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.domain.ExportId;
import org.jobrunr.scheduling.JobRequestScheduler;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class JobRunrScheduleAdapterTest {

    private final JobRequestScheduler scheduler = mock(JobRequestScheduler.class);

    @Test
    void enqueuesARequestCarryingOnlyTheExportId() {
        new JobRunrScheduleAdapter(scheduler).schedule(new ExportId("export-1"));

        verify(scheduler).enqueue(new RunExportJobRequest("export-1"));
    }
}
