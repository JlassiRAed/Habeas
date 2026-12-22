package dev.gdprexport.export.infra.out.storage;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobStorageException;
import com.azure.storage.blob.sas.BlobSasPermission;
import com.azure.storage.blob.sas.BlobServiceSasSignatureValues;
import dev.gdprexport.export.domain.ArchiveNotFoundException;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.port.out.ArchiveStoragePort;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

public class AzureBlobArchiveStorage implements ArchiveStoragePort {

    private static final String DOWNLOAD_DISPOSITION = "attachment; filename=\"personal-data-export.zip\"";
    private static final int NOT_FOUND = 404;

    private final BlobContainerClient container;
    private final Clock clock;

    public AzureBlobArchiveStorage(BlobContainerClient container, Clock clock) {
        this.container = container;
        this.clock = clock;
    }

    public void createContainer() {
        container.createIfNotExists();
    }

    @Override
    public void store(ExportId exportId, Path archive) {
        blobOf(exportId).uploadFromFile(archive.toString(), true);
    }

    @Override
    public InputStream open(ExportId exportId) {
        try {
            return blobOf(exportId).openInputStream();
        } catch (BlobStorageException failure) {
            throw missingOrRethrow(failure, exportId);
        }
    }

    @Override
    public URI temporaryLink(ExportId exportId, Duration validity) {
        BlobClient blob = blobOf(exportId);
        if (!blob.exists()) {
            throw new ArchiveNotFoundException(exportId);
        }
        BlobServiceSasSignatureValues access = new BlobServiceSasSignatureValues(
                OffsetDateTime.now(clock).plus(validity), new BlobSasPermission().setReadPermission(true))
                .setContentDisposition(DOWNLOAD_DISPOSITION);
        return URI.create(blob.getBlobUrl() + "?" + blob.generateSas(access));
    }

    @Override
    public void delete(ExportId exportId) {
        blobOf(exportId).deleteIfExists();
    }

    private BlobClient blobOf(ExportId exportId) {
        return container.getBlobClient(exportId.value() + ".zip");
    }

    private static RuntimeException missingOrRethrow(BlobStorageException failure, ExportId exportId) {
        return failure.getStatusCode() == NOT_FOUND ? new ArchiveNotFoundException(exportId) : failure;
    }
}
