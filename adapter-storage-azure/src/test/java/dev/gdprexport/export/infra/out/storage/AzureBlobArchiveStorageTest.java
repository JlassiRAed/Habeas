package dev.gdprexport.export.infra.out.storage;

import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobStorageException;
import dev.gdprexport.export.domain.ArchiveNotFoundException;
import dev.gdprexport.export.domain.ExportId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.azure.AzuriteContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class AzureBlobArchiveStorageTest {

    private static final ExportId EXPORT = new ExportId("export-1");

    @Container
    static final AzuriteContainer AZURITE = new AzuriteContainer("mcr.microsoft.com/azure-storage/azurite:3.38.0");

    @TempDir
    Path work;

    private final HttpClient http = HttpClient.newHttpClient();
    private BlobContainerClient container;
    private AzureBlobArchiveStorage storage;

    @BeforeEach
    void createEmptyContainer() {
        container = new BlobServiceClientBuilder().connectionString(AZURITE.getConnectionString())
                .buildClient().getBlobContainerClient("exports-" + UUID.randomUUID());
        storage = new AzureBlobArchiveStorage(container, Clock.systemUTC());
        storage.createContainer();
    }

    @Test
    void storedArchiveCanBeReadBack() throws IOException {
        storage.store(EXPORT, archive("first version"));

        assertThat(contentOf(storage.open(EXPORT))).isEqualTo("first version");
    }

    @Test
    void storingAgainReplacesTheArchive() throws IOException {
        storage.store(EXPORT, archive("first version"));
        storage.store(EXPORT, archive("second version"));

        assertThat(contentOf(storage.open(EXPORT))).isEqualTo("second version");
    }

    @Test
    void creatingTheContainerTwiceIsHarmless() throws IOException {
        storage.store(EXPORT, archive("kept"));

        storage.createContainer();

        assertThat(contentOf(storage.open(EXPORT))).isEqualTo("kept");
    }

    @Test
    void openingAnUnknownArchiveIsReportedAsNotFound() {
        assertThatThrownBy(() -> storage.open(EXPORT)).isInstanceOf(ArchiveNotFoundException.class);
    }

    @Test
    void failuresOtherThanNotFoundAreNotHiddenAsNotFound() {
        String wrongKey = Base64.getEncoder().encodeToString("wrong-key".getBytes(StandardCharsets.UTF_8));
        BlobContainerClient unauthorized = new BlobServiceClientBuilder()
                .connectionString(AZURITE.getConnectionString().replaceAll("AccountKey=[^;]+", "AccountKey=" + wrongKey))
                .buildClient().getBlobContainerClient(container.getBlobContainerName());

        assertThatThrownBy(() -> new AzureBlobArchiveStorage(unauthorized, Clock.systemUTC()).open(EXPORT))
                .isInstanceOf(BlobStorageException.class);
    }

    @Test
    void temporaryLinkDownloadsTheArchiveAsAnAttachment() throws Exception {
        storage.store(EXPORT, archive("my data"));

        HttpResponse<String> response = get(storage.temporaryLink(EXPORT, Duration.ofMinutes(15)));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("my data");
        assertThat(response.headers().firstValue("Content-Disposition"))
                .hasValue("attachment; filename=\"personal-data-export.zip\"");
    }

    @Test
    void temporaryLinkIsRefusedOnceExpired() throws Exception {
        storage.store(EXPORT, archive("my data"));

        assertThat(get(storage.temporaryLink(EXPORT, Duration.ofMinutes(-5))).statusCode()).isEqualTo(403);
    }

    @Test
    void temporaryLinkOnlyAllowsReading() throws Exception {
        storage.store(EXPORT, archive("my data"));
        URI link = storage.temporaryLink(EXPORT, Duration.ofMinutes(15));

        HttpResponse<String> overwrite = http.send(HttpRequest.newBuilder(link)
                .header("x-ms-blob-type", "BlockBlob")
                .PUT(HttpRequest.BodyPublishers.ofString("tampered")).build(), HttpResponse.BodyHandlers.ofString());

        assertThat(overwrite.statusCode()).isEqualTo(403);
        assertThat(contentOf(storage.open(EXPORT))).isEqualTo("my data");
    }

    @Test
    void temporaryLinkForAnUnknownArchiveIsReportedAsNotFound() {
        assertThatThrownBy(() -> storage.temporaryLink(EXPORT, Duration.ofMinutes(15)))
                .isInstanceOf(ArchiveNotFoundException.class);
    }

    @Test
    void theArchiveIsNotReachableWithoutASignature() throws Exception {
        storage.store(EXPORT, archive("my data"));
        URI bare = URI.create(container.getBlobClient(EXPORT.value() + ".zip").getBlobUrl());

        assertThat(get(bare).statusCode()).isNotEqualTo(200);
    }

    @Test
    void deletedArchiveIsGone() throws IOException {
        storage.store(EXPORT, archive("my data"));

        storage.delete(EXPORT);
        storage.delete(EXPORT);

        assertThatThrownBy(() -> storage.open(EXPORT)).isInstanceOf(ArchiveNotFoundException.class);
    }

    private Path archive(String content) throws IOException {
        return Files.writeString(work.resolve("export.zip"), content, StandardCharsets.UTF_8);
    }

    private HttpResponse<String> get(URI uri) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String contentOf(InputStream in) throws IOException {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
