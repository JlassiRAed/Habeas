package dev.gdprexport.export.infra.out.jobrunr;

import org.jobrunr.jobs.lambdas.JobRequest;

public record ExpireArchivesJobRequest() implements JobRequest {

    @Override
    public Class<ExpireArchivesJobHandler> getJobRequestHandler() {
        return ExpireArchivesJobHandler.class;
    }
}
