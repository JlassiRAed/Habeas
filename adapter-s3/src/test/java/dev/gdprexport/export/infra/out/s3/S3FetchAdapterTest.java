package dev.gdprexport.export.infra.out.s3;

import dev.gdprexport.export.domain.BinaryFile;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.domain.FetchException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class S3FetchAdapterTest {

    private static final String BUCKET = "uploads";

    @Container
    static final GenericContainer<?> S3_MOCK = new GenericContainer<>("adobe/s3mock:5.2.3")
            .withExposedPorts(9090)
            .waitingFor(Wait.forHttp("/").forPort(9090).forStatusCodeMatching(code -> code < 500));

    private static S3Client s3;
    private static S3FetchAdapter adapter;

    @BeforeAll
    static void connect() {
        s3 = S3Client.builder()
                .endpointOverride(URI.create("http://" + S3_MOCK.getHost() + ":" + S3_MOCK.getMappedPort(9090)))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("demo-access-key", "demo-secret-key")))
                .build();
        s3.createBucket(request -> request.bucket(BUCKET));
        put("avatars/42/me.png", "png-of-42");
        put("avatars/420/other.png", "png-of-420");
        put("documents/42/contracts/2025.pdf", "pdf");
        put("documents/42/contracts/", "");
        adapter = new S3FetchAdapter("uploads", s3, BUCKET);
    }

    @AfterAll
    static void disconnect() {
        s3.close();
    }

    private static void put(String key, String content) {
        s3.putObject(request -> request.bucket(BUCKET).key(key), RequestBody.fromString(content));
    }

    private static DatasetSpec dataset(String entity) {
        return DatasetSpec.named("files").source("uploads").entity(entity).matchField("userId").build();
    }

    private static String contentOf(DataRecord record) throws IOException {
        try (var in = ((BinaryFile) record.get("file")).content().open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void supportsOnlyItsOwnSource() {
        assertThat(adapter.supports("uploads")).isTrue();
        assertThat(adapter.supports("shop")).isFalse();
    }

    @Test
    void fetchesTheFilesOfTheSubjectWithTheirContent() throws IOException {
        List<DataRecord> records = adapter.fetch(dataset("avatars/{userId}/"), "42").toList();

        assertThat(records).singleElement().satisfies(record -> {
            assertThat(((BinaryFile) record.get("file")).fileName()).isEqualTo("me.png");
            assertThat(record.get("size")).isEqualTo(9L);
            assertThat(record.get("lastModified")).isNotNull();
        });
        assertThat(contentOf(records.getFirst())).isEqualTo("png-of-42");
    }

    @Test
    void doesNotReturnTheFilesOfAnotherSubjectWhoseIdStartsTheSame() {
        List<DataRecord> records = adapter.fetch(dataset("avatars/{userId}"), "42").toList();

        assertThat(records).extracting(record -> ((BinaryFile) record.get("file")).fileName())
                .containsExactly("me.png");
    }

    @Test
    void keepsTheSubFolderInTheFileNameAndSkipsFolderMarkers() {
        List<DataRecord> records = adapter.fetch(dataset("documents/{userId}/"), "42").toList();

        assertThat(records).extracting(record -> ((BinaryFile) record.get("file")).fileName())
                .containsExactly("contracts/2025.pdf");
    }

    @Test
    void returnsNothingWhenTheSubjectHasNoFile() {
        assertThat(adapter.fetch(dataset("avatars/{userId}/"), "7")).isEmpty();
    }

    @Test
    void refusesAnEntityWithoutThePlaceholderBecauseItWouldExposeEveryonesFiles() {
        assertThatThrownBy(() -> adapter.fetch(dataset("avatars/"), "42"))
                .isInstanceOf(FetchException.class).hasMessageContaining("{userId}");
    }

    @Test
    void refusesASubjectIdThatCouldEscapeItsFolder() {
        assertThatThrownBy(() -> adapter.fetch(dataset("avatars/{userId}/"), "42/../43"))
                .isInstanceOf(FetchException.class);
        assertThatThrownBy(() -> adapter.fetch(dataset("avatars/{userId}/"), ".."))
                .isInstanceOf(FetchException.class);
    }

    @Test
    void failsWithAnExceptionNamingTheDatasetWhenTheBucketDoesNotExist() {
        var missing = new S3FetchAdapter("uploads", s3, "no-such-bucket");

        assertThatThrownBy(() -> missing.fetch(dataset("avatars/{userId}/"), "42"))
                .isInstanceOf(FetchException.class).hasMessageContaining("files");
    }
}
