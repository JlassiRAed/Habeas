package dev.gdprexport.export.infra.in.rest;

import dev.gdprexport.export.domain.DownloadLink;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.ExportState;
import dev.gdprexport.export.domain.SubjectId;
import dev.gdprexport.export.domain.UnknownExportException;
import dev.gdprexport.export.port.in.CreateDownloadLinkUseCase;
import dev.gdprexport.export.port.in.DownloadArchiveUseCase;
import dev.gdprexport.export.port.in.GetExportStatusUseCase;
import dev.gdprexport.export.port.in.RequestExportUseCase;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/exports")
public class ExportController {

    private static final String ARCHIVE_NAME = "personal-data-export.zip";

    private final RequestExportUseCase requestExport;
    private final GetExportStatusUseCase exportStatus;
    private final DownloadArchiveUseCase downloadArchive;
    private final CreateDownloadLinkUseCase createDownloadLink;

    public ExportController(RequestExportUseCase requestExport, GetExportStatusUseCase exportStatus,
                            DownloadArchiveUseCase downloadArchive, CreateDownloadLinkUseCase createDownloadLink) {
        this.requestExport = requestExport;
        this.exportStatus = exportStatus;
        this.downloadArchive = downloadArchive;
        this.createDownloadLink = createDownloadLink;
    }

    @PostMapping
    public ResponseEntity<ExportView> request(@RequestBody ExportRequest request) {
        ExportId exportId = requestExport.request(subjectOf(request));
        return ResponseEntity.accepted()
                .location(URI.create("/exports/" + exportId.value()))
                .body(ExportView.of(stateOf(exportId)));
    }

    @GetMapping("/{exportId}")
    public ExportView status(@PathVariable String exportId) {
        return ExportView.of(stateOf(new ExportId(exportId)));
    }

    @GetMapping("/{exportId}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable String exportId) {
        InputStreamResource archive = new InputStreamResource(downloadArchive.download(new ExportId(exportId)));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(ARCHIVE_NAME).build().toString())
                .body(archive);
    }

    @PostMapping("/{exportId}/download-link")
    public DownloadLinkView downloadLink(@PathVariable String exportId) {
        DownloadLink link = createDownloadLink.createLink(new ExportId(exportId));
        return new DownloadLinkView(link.url().toString(), link.expiresAt());
    }

    private static SubjectId subjectOf(ExportRequest request) {
        try {
            return new SubjectId(request.subjectId());
        } catch (IllegalArgumentException failure) {
            throw new InvalidRequestException(failure.getMessage());
        }
    }

    private ExportState stateOf(ExportId exportId) {
        return exportStatus.statusOf(exportId).orElseThrow(() -> new UnknownExportException(exportId));
    }
}
