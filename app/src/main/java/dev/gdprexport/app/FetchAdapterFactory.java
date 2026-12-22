package dev.gdprexport.app;

import dev.gdprexport.export.infra.in.config.SourceSettings;
import com.mongodb.client.MongoClients;
import dev.gdprexport.export.infra.out.filesystem.FilesystemFetchAdapter;
import dev.gdprexport.export.infra.out.jdbc.PostgresFetchAdapter;
import dev.gdprexport.export.infra.out.mongodb.MongoFetchAdapter;
import dev.gdprexport.export.infra.out.s3.S3FetchAdapter;
import dev.gdprexport.export.port.out.FetchDatasetPort;
import org.postgresql.ds.PGSimpleDataSource;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.net.URI;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FetchAdapterFactory implements AutoCloseable {

    private static final Map<String, Builder> BUILDERS =
            Map.of("postgres", FetchAdapterFactory::postgres, "mongodb", FetchAdapterFactory::mongodb,
                    "s3", FetchAdapterFactory::s3,
                    "filesystem", FetchAdapterFactory::filesystem);

    private final List<AutoCloseable> resources = new ArrayList<>();

    public List<FetchDatasetPort> create(List<SourceSettings> sources) {
        return sources.stream().map(this::adapterFor).toList();
    }

    @Override
    public void close() {
        resources.forEach(FetchAdapterFactory::closeQuietly);
        resources.clear();
    }

    private FetchDatasetPort adapterFor(SourceSettings source) {
        Builder builder = BUILDERS.get(source.type());
        if (builder == null) {
            throw new UnsupportedTypeException("source", source.name(), source.type(), BUILDERS.keySet());
        }
        return builder.build(source, resources);
    }

    private static void closeQuietly(AutoCloseable resource) {
        try {
            resource.close();
        } catch (Exception ignored) {
            // shutting down: nothing useful can be done with a failed close
        }
    }

    @FunctionalInterface
    private interface Builder {
        FetchDatasetPort build(SourceSettings source, List<AutoCloseable> resources);
    }

    private static FetchDatasetPort postgres(SourceSettings source, List<AutoCloseable> resources) {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(setting(source, "url"));
        dataSource.setUser(setting(source, "username"));
        dataSource.setPassword(setting(source, "password"));
        return new PostgresFetchAdapter(source.name(), dataSource);
    }

    private static FetchDatasetPort mongodb(SourceSettings source, List<AutoCloseable> resources) {
        var client = MongoClients.create(setting(source, "url"));
        resources.add(client);
        return new MongoFetchAdapter(source.name(), client.getDatabase(setting(source, "database")));
    }

    private static FetchDatasetPort s3(SourceSettings source, List<AutoCloseable> resources) {
        var credentials = AwsBasicCredentials.create(setting(source, "access-key"), setting(source, "secret-key"));
        var client = S3Client.builder()
                .region(Region.of(setting(source, "region")))
                .credentialsProvider(StaticCredentialsProvider.create(credentials));
        Optional.ofNullable(source.connection().get("endpoint"))
                .ifPresent(endpoint -> client.endpointOverride(URI.create(endpoint)).forcePathStyle(true));
        var s3 = client.build();
        resources.add(s3);
        return new S3FetchAdapter(source.name(), s3, setting(source, "bucket"));
    }

    private static FetchDatasetPort filesystem(SourceSettings source, List<AutoCloseable> resources) {
        return new FilesystemFetchAdapter(source.name(), Path.of(setting(source, "root")));
    }

    private static String setting(SourceSettings source, String key) {
        String value = source.connection().get(key);
        if (value == null) {
            throw new IllegalArgumentException("source '" + source.name() + "' needs the connection setting '" + key + "'");
        }
        return value;
    }
}
