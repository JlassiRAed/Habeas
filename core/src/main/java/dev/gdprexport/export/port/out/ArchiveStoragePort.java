package dev.gdprexport.export.port.out;

import dev.gdprexport.export.domain.ExportId;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;

public interface ArchiveStoragePort {

    void store(ExportId exportId, Path archive);

    InputStream open(ExportId exportId);

    URI temporaryLink(ExportId exportId, Duration validity);

    void delete(ExportId exportId);
}
