package dev.gdprexport.export.port.in;

import dev.gdprexport.export.domain.ExportId;

import java.io.InputStream;

public interface DownloadArchiveUseCase {

    InputStream download(ExportId exportId);
}
