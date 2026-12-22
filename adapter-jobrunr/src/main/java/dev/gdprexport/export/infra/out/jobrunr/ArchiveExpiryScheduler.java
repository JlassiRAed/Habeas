package dev.gdprexport.export.infra.out.jobrunr;

import org.jobrunr.scheduling.JobRequestScheduler;

public class ArchiveExpiryScheduler {

    static final String JOB_ID = "archive-expiry";

    private final JobRequestScheduler scheduler;
    private final String cron;

    public ArchiveExpiryScheduler(JobRequestScheduler scheduler, String cron) {
        this.scheduler = scheduler;
        this.cron = cron;
    }

    public void register() {
        scheduler.scheduleRecurrently(JOB_ID, cron, new ExpireArchivesJobRequest());
    }
}
