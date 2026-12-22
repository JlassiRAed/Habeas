package dev.gdprexport.export.port.in;

import dev.gdprexport.export.domain.DownloadLink;
import dev.gdprexport.export.domain.ExportId;

public interface CreateDownloadLinkUseCase {

    DownloadLink createLink(ExportId exportId);
}
