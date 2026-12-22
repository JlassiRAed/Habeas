package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.ExportIncompleteException;
import dev.gdprexport.export.port.in.RunExportUseCase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RunExportJobHandlerTest {

    private final RunExportUseCase runExport = mock(RunExportUseCase.class);
    private final RunExportJobHandler handler = new RunExportJobHandler(runExport);

    @Test
    void runsTheExportNamedByTheRequest() {
        handler.run(new RunExportJobRequest("export-1"));

        verify(runExport).run(new ExportId("export-1"));
    }

    @Test
    void letsAnIncompleteExportFailSoTheJobIsRetried() {
        doThrow(new ExportIncompleteException(new ExportId("export-1"))).when(runExport).run(new ExportId("export-1"));

        assertThatThrownBy(() -> handler.run(new RunExportJobRequest("export-1")))
                .isInstanceOf(ExportIncompleteException.class);
    }

    @Test
    void theRequestIsHandledByThisHandler() {
        assertThat(new RunExportJobRequest("export-1").getJobRequestHandler()).isEqualTo(RunExportJobHandler.class);
    }
}
