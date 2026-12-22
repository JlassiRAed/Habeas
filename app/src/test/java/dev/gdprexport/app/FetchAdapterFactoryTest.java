package dev.gdprexport.app;

import dev.gdprexport.export.infra.in.config.SourceSettings;
import dev.gdprexport.export.infra.out.filesystem.FilesystemFetchAdapter;
import dev.gdprexport.export.infra.out.jdbc.PostgresFetchAdapter;
import dev.gdprexport.export.infra.out.mongodb.MongoFetchAdapter;
import dev.gdprexport.export.infra.out.s3.S3FetchAdapter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FetchAdapterFactoryTest {

    private final FetchAdapterFactory factory = new FetchAdapterFactory();

    @Test
    void createsAPostgresAdapterForEachPostgresSource() {
        var shop = new SourceSettings("shop", "postgres",
                Map.of("url", "jdbc:postgresql://localhost/shop", "username", "u", "password", "p"));

        var adapters = factory.create(List.of(shop));

        assertThat(adapters).singleElement().isInstanceOf(PostgresFetchAdapter.class);
        assertThat(adapters.getFirst().supports("shop")).isTrue();
    }

    @Test
    void createsAMongoAdapterForAMongodbSource() {
        var crm = new SourceSettings("crm", "mongodb", Map.of("url", "mongodb://localhost:27017", "database", "crm"));

        var adapters = factory.create(List.of(crm));

        assertThat(adapters).singleElement().isInstanceOf(MongoFetchAdapter.class);
        assertThat(adapters.getFirst().supports("crm")).isTrue();
    }

    @Test
    void createsAnS3AdapterForAnS3Source() {
        var uploads = new SourceSettings("uploads", "s3", Map.of("endpoint", "http://localhost:9090", "region", "us-east-1",
                "access-key", "a", "secret-key", "s", "bucket", "uploads"));

        var adapters = factory.create(List.of(uploads));

        assertThat(adapters).singleElement().isInstanceOf(S3FetchAdapter.class);
        assertThat(adapters.getFirst().supports("uploads")).isTrue();
    }

    @Test
    void createsAFilesystemAdapterForAFilesystemSource() {
        var disk = new SourceSettings("disk", "filesystem", Map.of("root", "/data"));

        var adapters = factory.create(List.of(disk));

        assertThat(adapters).singleElement().isInstanceOf(FilesystemFetchAdapter.class);
        assertThat(adapters.getFirst().supports("disk")).isTrue();
    }

    @Test
    void closingTheFactoryClosesTheClientsItCreatedAndCanBeRepeated() {
        var crm = new SourceSettings("crm", "mongodb", Map.of("url", "mongodb://localhost:27017", "database", "crm"));
        var uploads = new SourceSettings("uploads", "s3", Map.of("region", "us-east-1",
                "access-key", "a", "secret-key", "s", "bucket", "uploads"));
        factory.create(List.of(crm, uploads));

        factory.close();

        factory.close();
    }

    @Test
    void rejectsAnUnsupportedSourceTypeAndListsTheSupportedOnes() {
        var legacy = new SourceSettings("legacy", "cobol", Map.of());

        assertThatThrownBy(() -> factory.create(List.of(legacy)))
                .isInstanceOf(UnsupportedTypeException.class)
                .hasMessageContaining("legacy")
                .hasMessageContaining("cobol")
                .hasMessageContaining("postgres");
    }

    @Test
    void rejectsAPostgresSourceMissingAConnectionSetting() {
        var incomplete = new SourceSettings("shop", "postgres", Map.of("url", "jdbc:postgresql://localhost/shop"));

        assertThatThrownBy(() -> factory.create(List.of(incomplete)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("username");
    }
}
