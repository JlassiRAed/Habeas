package dev.gdprexport.export.infra.out.s3;

import dev.gdprexport.export.domain.BinaryFile;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.domain.FetchException;
import dev.gdprexport.export.port.out.FetchDatasetPort;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class S3FetchAdapter implements FetchDatasetPort {

    private static final String FOLDER_SEPARATOR = "/";

    private final String source;
    private final S3Client s3;
    private final String bucket;

    public S3FetchAdapter(String source, S3Client s3, String bucket) {
        this.source = source;
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public boolean supports(String source) {
        return this.source.equals(source);
    }

    @Override
    public Stream<DataRecord> fetch(DatasetSpec dataset, Object key) {
        String prefix = prefixOf(dataset, String.valueOf(key));
        try {
            List<S3Object> objects = s3.listObjectsV2Paginator(request -> request.bucket(bucket).prefix(prefix))
                    .contents().stream()
                    .filter(object -> !object.key().endsWith(FOLDER_SEPARATOR))
                    .toList();
            return objects.stream().map(object -> toRecord(object, prefix));
        } catch (SdkException failure) {
            throw new FetchException(dataset.name(), failure);
        }
    }

    private static String prefixOf(DatasetSpec dataset, String key) {
        String placeholder = "{" + dataset.matchField() + "}";
        if (!dataset.entity().contains(placeholder)) {
            throw new FetchException(dataset.name(), "the entity must contain the placeholder " + placeholder);
        }
        if (key.isBlank() || key.contains(FOLDER_SEPARATOR) || key.contains("..")) {
            throw new FetchException(dataset.name(), "the subject id cannot be used in a storage path");
        }
        String prefix = dataset.entity().replace(placeholder, key);
        return prefix.endsWith(FOLDER_SEPARATOR) ? prefix : prefix + FOLDER_SEPARATOR;
    }

    private DataRecord toRecord(S3Object object, String prefix) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("file", new BinaryFile(object.key().substring(prefix.length()), () -> open(object.key())));
        fields.put("size", object.size());
        fields.put("lastModified", object.lastModified());
        return DataRecord.of(fields);
    }

    private InputStream open(String objectKey) {
        return s3.getObject(GetObjectRequest.builder().bucket(bucket).key(objectKey).build());
    }
}
