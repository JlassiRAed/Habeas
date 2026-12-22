package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.Category;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.port.out.ArchiveSession;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static java.util.stream.Collectors.joining;

final class StagedArchive implements ArchiveSession {

    private static final String DATA_JSON = "data.json";
    private static final String DATA_CSV = "data.csv";
    private static final String MANIFEST = "manifest.json";
    private static final String README = "README.txt";
    private static final int FORMAT_VERSION = 1;

    private final Path root;
    private final Path content;
    private final Clock clock;

    StagedArchive(Path root, Clock clock) {
        this.root = root;
        this.content = root.resolve("content");
        this.clock = clock;
    }

    @Override
    public void write(Category category, Stream<DataRecord> records) {
        Path directory = content.resolve(Slug.of(category.label()));
        deleteRecursively(directory.resolve(AttachedFiles.FOLDER));
        AttachedFiles attachments = new AttachedFiles(directory);
        List<DataRecord> rows = records.map(attachments::store).toList();
        io(() -> Files.createDirectories(directory));
        writeAtomically(directory.resolve(DATA_JSON), out -> ArchiveJson.MAPPER.writeValue(out,
                new ArchiveJson.CategoryFile(category.label(), rows.stream().map(ArchiveJson::asMap).toList())));
        writeAtomically(directory.resolve(DATA_CSV), out -> out.write(Csv.render(rows).getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public Path seal() {
        List<ArchiveJson.ManifestCategory> categories = categories();
        writeAtomically(content.resolve(MANIFEST), out -> ArchiveJson.MAPPER.writeValue(out,
                new ArchiveJson.Manifest(FORMAT_VERSION, clock.instant(), categories)));
        writeAtomically(content.resolve(README), out -> out.write(readme(categories).getBytes(StandardCharsets.UTF_8)));
        return zipContent();
    }

    @Override
    public void release() {
        deleteRecursively(root);
    }

    private static void deleteRecursively(Path path) {
        if (Files.exists(path)) {
            io(() -> {
                try (Stream<Path> files = Files.walk(path)) {
                    files.sorted(Comparator.reverseOrder()).forEach(file -> io(() -> Files.delete(file)));
                }
            });
        }
    }

    private List<ArchiveJson.ManifestCategory> categories() {
        return ioResult(() -> {
            try (Stream<Path> directories = Files.list(content)) {
                return directories
                        .filter(directory -> Files.exists(directory.resolve(DATA_JSON)))
                        .sorted()
                        .map(this::summaryOf)
                        .toList();
            }
        });
    }

    private ArchiveJson.ManifestCategory summaryOf(Path directory) {
        ArchiveJson.CategoryFile file = ioResult(() -> {
            try (InputStream in = Files.newInputStream(directory.resolve(DATA_JSON))) {
                return ArchiveJson.MAPPER.readValue(in, ArchiveJson.CategoryFile.class);
            }
        });
        String folder = directory.getFileName().toString();
        List<String> attached = ioResult(() -> {
            Path files = directory.resolve(AttachedFiles.FOLDER);
            if (!Files.isDirectory(files)) {
                return List.<String>of();
            }
            try (Stream<Path> names = Files.list(files)) {
                return names.map(name -> folder + "/" + AttachedFiles.FOLDER + "/" + name.getFileName()).sorted().toList();
            }
        });
        return new ArchiveJson.ManifestCategory(file.category(), file.records().size(),
                Stream.concat(Stream.of(folder + "/" + DATA_JSON, folder + "/" + DATA_CSV), attached.stream()).toList());
    }

    private String readme(List<ArchiveJson.ManifestCategory> categories) {
        String listing = categories.stream()
                .map(category -> "  %s  %s (%d records)".formatted(
                        category.files().getFirst().split("/")[0] + "/", category.category(), category.records()))
                .collect(joining("\n"));
        return """
                Your personal data export
                Generated on %s

                This archive contains the personal data held about you, grouped by category.
                Each category has its own folder with two files:
                  data.json  every detail, including related items (for example the lines of an order)
                  data.csv   the main records as a table you can open in a spreadsheet
                A category may also contain a files folder with the documents you uploaded.

                Categories
                %s

                manifest.json describes this archive in a machine-readable form.
                """.formatted(clock.instant(), listing);
    }

    private Path zipContent() {
        Path zip = root.resolve("export.zip");
        io(() -> {
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip));
                 Stream<Path> files = Files.walk(content)) {
                files.filter(Files::isRegularFile).sorted().forEach(file -> io(() -> addEntry(out, file)));
            }
        });
        return zip;
    }

    private void addEntry(ZipOutputStream out, Path file) throws IOException {
        out.putNextEntry(new ZipEntry(content.relativize(file).toString().replace('\\', '/')));
        Files.copy(file, out);
        out.closeEntry();
    }

    private static void writeAtomically(Path target, OutputWriter writer) {
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(temporary)) {
            writer.write(out);
            out.close();
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            throw new ArchiveException("could not write " + target.getFileName(), failure);
        } finally {
            io(() -> Files.deleteIfExists(temporary));
        }
    }

    private static void io(IoAction action) {
        ioResult(() -> {
            action.run();
            return null;
        });
    }

    private static <T> T ioResult(IoSupplier<T> supplier) {
        try {
            return supplier.get();
        } catch (IOException failure) {
            throw new ArchiveException("archive file operation failed", failure);
        }
    }

    @FunctionalInterface
    private interface IoAction {
        void run() throws IOException;
    }

    @FunctionalInterface
    private interface IoSupplier<T> {
        T get() throws IOException;
    }

    @FunctionalInterface
    private interface OutputWriter {
        void write(OutputStream out) throws IOException;
    }
}
