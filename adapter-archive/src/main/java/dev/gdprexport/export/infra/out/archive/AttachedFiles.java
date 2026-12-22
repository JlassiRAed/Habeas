package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.BinaryFile;
import dev.gdprexport.export.domain.DataRecord;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class AttachedFiles {

    static final String FOLDER = "files";

    private final Path directory;
    private final Set<String> usedNames = new HashSet<>();

    AttachedFiles(Path categoryDirectory) {
        this.directory = categoryDirectory.resolve(FOLDER);
    }

    DataRecord store(DataRecord record) {
        Map<String, Object> fields = new LinkedHashMap<>();
        record.fields().forEach((name, value) -> fields.put(name, value instanceof BinaryFile file ? copy(file) : value));
        Map<String, List<DataRecord>> children = record.children().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey,
                        entry -> entry.getValue().stream().map(this::store).toList(),
                        (first, second) -> second, LinkedHashMap::new));
        return new DataRecord(fields, children);
    }

    private String copy(BinaryFile file) {
        String name = uniqueName(safeName(file.fileName()));
        Path target = directory.resolve(name);
        try (InputStream in = file.content().open()) {
            Files.createDirectories(directory);
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            throw new ArchiveException("could not store an attached file", failure);
        }
        return FOLDER + "/" + name;
    }

    private String uniqueName(String name) {
        String candidate = name;
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        for (int copy = 2; !usedNames.add(candidate.toLowerCase()); copy++) {
            candidate = stem + "-" + copy + extension;
        }
        return candidate;
    }

    private static String safeName(String fileName) {
        String lastSegment = fileName.substring(Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1);
        String safe = lastSegment.replaceAll("[^\\p{L}\\p{N}._ -]", "_").replaceAll("^\\.+", "_");
        return safe.isBlank() ? "file" : safe;
    }
}
