package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.port.in.ExpireArchivesUseCase;
import org.jobrunr.jobs.annotations.Job;
import org.jobrunr.jobs.lambdas.JobRequestHandler;

public class ExpireArchivesJobHandler implements JobRequestHandler<ExpireArchivesJobRequest> {

    private final ExpireArchivesUseCase expireArchives;

    public ExpireArchivesJobHandler(ExpireArchivesUseCase expireArchives) {
        this.expireArchives = expireArchives;
    }

    @Override
    @Job(name = "Archive expiry")
    public void run(ExpireArchivesJobRequest request) {
        expireArchives.expire();
    }
}
