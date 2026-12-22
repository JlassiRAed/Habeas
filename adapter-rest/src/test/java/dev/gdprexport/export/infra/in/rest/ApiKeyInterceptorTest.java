package dev.gdprexport.export.infra.in.rest;

import dev.gdprexport.export.domain.ExportEvent;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.ExportState;
import dev.gdprexport.export.domain.SubjectId;
import dev.gdprexport.export.port.in.GetExportStatusUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiKeyInterceptorTest {

    private static final ExportId ID = new ExportId("export-1");

    private final GetExportStatusUseCase exportStatus = mock(GetExportStatusUseCase.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ExportController(null, exportStatus, null, null))
            .addInterceptors(new ApiKeyInterceptor("s3cret"))
            .build();

    @Test
    void refusesARequestWithoutAKey() throws Exception {
        mvc.perform(get("/exports/export-1")).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesARequestWithTheWrongKey() throws Exception {
        mvc.perform(get("/exports/export-1").header("X-Api-Key", "guess")).andExpect(status().isUnauthorized());
    }

    @Test
    void letsARequestWithTheRightKeyThrough() throws Exception {
        when(exportStatus.statusOf(ID)).thenReturn(Optional.of(
                ExportState.replay(List.of(new ExportEvent.Requested(ID, Instant.EPOCH, new SubjectId("user-1"))))));

        mvc.perform(get("/exports/export-1").header("X-Api-Key", "s3cret")).andExpect(status().isOk());
    }

    @Test
    void theApiCannotBeStartedWithoutAKey() {
        assertThatThrownBy(() -> new ApiKeyInterceptor(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ApiKeyInterceptor(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
