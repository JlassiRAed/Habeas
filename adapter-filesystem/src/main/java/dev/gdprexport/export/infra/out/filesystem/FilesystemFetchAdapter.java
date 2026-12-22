package dev.gdprexport.export.infra.out.filesystem;

import dev.gdprexport.export.domain.BinaryFile;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.domain.FetchException;
import dev.gdprexport.export.domain.SubjectFolder;
import dev.gdprexport.export.port.out.FetchDatasetPort;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class FilesystemFetchAdapter implements FetchDatasetPort {

    private final String source;
    private final Path root;

    public FilesystemFetchAdapter(String source, Path root) {
        this.source = source;
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    public boolean supports(String source) {
        return this.source.equals(source);
    }

    @Override
    public Stream<DataRecord> fetch(DatasetSpec dataset, Object key) {
        Path folder = root.resolve(SubjectFolder.of(dataset, key)).normalize();
        if (!folder.startsWith(root)) {
            throw new FetchException(dataset.name(), "the entity points outside the source root");
        }
        try (Stream<Path> files = Files.isDirectory(folder) ? Files.walk(folder) : Stream.empty()) {
            List<DataRecord> records = files
                    .filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                    .sorted()
                    .map(file -> toRecord(folder, file))
                    .toList();
            return records.stream();
        } catch (IOException | RuntimeException failure) {
            throw new FetchException(dataset.name(), failure);
        }
    }

    private static DataRecord toRecord(Path folder, Path file) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("file", new BinaryFile(folder.relativize(file).toString().replace('\\', '/'),
                    () -> Files.newInputStream(file)));
            fields.put("size", attributes.size());
            fields.put("lastModified", attributes.lastModifiedTime().toInstant());
            return DataRecord.of(fields);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
