package dev.gdprexport.export.infra.out.jobrunr;

import org.jobrunr.jobs.lambdas.JobRequest;

public record RunExportJobRequest(String exportId) implements JobRequest {

    @Override
    public Class<RunExportJobHandler> getJobRequestHandler() {
        return RunExportJobHandler.class;
    }
}
