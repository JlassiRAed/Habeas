package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.port.in.RunExportUseCase;
import org.jobrunr.jobs.annotations.Job;
import org.jobrunr.jobs.lambdas.JobRequestHandler;

public class RunExportJobHandler implements JobRequestHandler<RunExportJobRequest> {

    private final RunExportUseCase runExport;

    public RunExportJobHandler(RunExportUseCase runExport) {
        this.runExport = runExport;
    }

    @Override
    @Job(name = "Personal data export")
    public void run(RunExportJobRequest request) {
        runExport.run(new ExportId(request.exportId()));
    }
}
