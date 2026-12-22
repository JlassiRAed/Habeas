package dev.gdprexport.export.infra.in.rest;

import dev.gdprexport.export.domain.ArchiveNotFoundException;
import dev.gdprexport.export.domain.ArchiveNotReadyException;
import dev.gdprexport.export.domain.DownloadLink;
import dev.gdprexport.export.domain.ExportEvent;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.ExportState;
import dev.gdprexport.export.domain.SubjectId;
import dev.gdprexport.export.domain.UnknownExportException;
import dev.gdprexport.export.port.in.CreateDownloadLinkUseCase;
import dev.gdprexport.export.port.in.DownloadArchiveUseCase;
import dev.gdprexport.export.port.in.GetExportStatusUseCase;
import dev.gdprexport.export.port.in.RequestExportUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExportControllerTest {

    private static final ExportId ID = new ExportId("export-1");
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private final RequestExportUseCase requestExport = mock(RequestExportUseCase.class);
    private final GetExportStatusUseCase exportStatus = mock(GetExportStatusUseCase.class);
    private final DownloadArchiveUseCase downloadArchive = mock(DownloadArchiveUseCase.class);
    private final CreateDownloadLinkUseCase createDownloadLink = mock(CreateDownloadLinkUseCase.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ExportController(requestExport, exportStatus, downloadArchive, createDownloadLink))
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void requestingAnExportIsAcceptedAndPointsToItsStatus() throws Exception {
        when(requestExport.request(new SubjectId("user-1"))).thenReturn(ID);
        when(exportStatus.statusOf(ID)).thenReturn(Optional.of(pendingExport()));

        mvc.perform(post("/exports").contentType(MediaType.APPLICATION_JSON).content("{\"subjectId\":\"user-1\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/exports/export-1"))
                .andExpect(content().json("{\"exportId\":\"export-1\",\"status\":\"PENDING\"}"));
    }

    @Test
    void aBlankSubjectIsABadRequest() throws Exception {
        mvc.perform(post("/exports").contentType(MediaType.APPLICATION_JSON).content("{\"subjectId\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void statusListsExportedAndFailedCategories() throws Exception {
        when(exportStatus.statusOf(ID)).thenReturn(Optional.of(ExportState.replay(List.of(
                new ExportEvent.Requested(ID, NOW, new SubjectId("user-1")),
                new ExportEvent.CategoryExported(ID, NOW, "profile"),
                new ExportEvent.CategoryFailed(ID, NOW, "orders", "IllegalStateException")))));

        mvc.perform(get("/exports/export-1"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"exportId":"export-1","status":"PARTIALLY_FAILED",
                         "exportedCategories":["profile"],"failedCategories":["orders"]}"""));
    }

    @Test
    void statusOfAnUnknownExportIsNotFound() throws Exception {
        when(exportStatus.statusOf(ID)).thenReturn(Optional.empty());

        mvc.perform(get("/exports/export-1")).andExpect(status().isNotFound());
    }

    @Test
    void downloadStreamsTheArchiveAsAGenericallyNamedZip() throws Exception {
        when(downloadArchive.download(ID)).thenReturn(new ByteArrayInputStream("zip-bytes".getBytes()));

        mvc.perform(get("/exports/export-1/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/zip"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"personal-data-export.zip\""))
                .andExpect(content().string("zip-bytes"));
    }

    @Test
    void downloadBeforeCompletionIsAConflict() throws Exception {
        when(downloadArchive.download(ID)).thenThrow(new ArchiveNotReadyException(ID));

        mvc.perform(get("/exports/export-1/download")).andExpect(status().isConflict());
    }

    @Test
    void downloadOfAnExpiredArchiveIsGone() throws Exception {
        when(downloadArchive.download(ID)).thenThrow(new ArchiveNotFoundException(ID));

        mvc.perform(get("/exports/export-1/download")).andExpect(status().isGone());
    }

    @Test
    void downloadOfAnUnknownExportIsNotFound() throws Exception {
        when(downloadArchive.download(ID)).thenThrow(new UnknownExportException(ID));

        mvc.perform(get("/exports/export-1/download"))
                .andExpect(status().isNotFound())
                .andExpect(content().json("{\"detail\":\"This export does not exist.\"}"));
    }

    @Test
    void aDownloadLinkIsReturnedWithItsExpiry() throws Exception {
        when(createDownloadLink.createLink(ID)).thenReturn(
                new DownloadLink(URI.create("https://storage.example/export.zip?sig=abc"), NOW));

        mvc.perform(post("/exports/export-1/download-link"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"url\":\"https://storage.example/export.zip?sig=abc\","
                        + "\"expiresAt\":\"2026-01-01T10:00:00Z\"}"));
    }

    @Test
    void aDownloadLinkForAnIncompleteExportIsAConflict() throws Exception {
        when(createDownloadLink.createLink(ID)).thenThrow(new ArchiveNotReadyException(ID));

        mvc.perform(post("/exports/export-1/download-link")).andExpect(status().isConflict());
    }

    private static ExportState pendingExport() {
        return ExportState.replay(List.of(new ExportEvent.Requested(ID, NOW, new SubjectId("user-1"))));
    }
}
