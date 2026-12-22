package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.port.out.ScheduleExportPort;
import org.jobrunr.scheduling.JobRequestScheduler;

public class JobRunrScheduleAdapter implements ScheduleExportPort {

    private final JobRequestScheduler scheduler;

    public JobRunrScheduleAdapter(JobRequestScheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public void schedule(ExportId exportId) {
        scheduler.enqueue(new RunExportJobRequest(exportId.value()));
    }
}
