package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.BinaryFile;
import dev.gdprexport.export.domain.Category;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.port.out.ArchiveSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ZipArchiveAdapterTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
    private static final ExportId EXPORT = new ExportId("export-1");
    private static final Category PROFILE = category("profile", "Your profile");
    private static final Category ORDERS = category("orders", "Orders & purchases");

    @TempDir
    Path work;

    @Test
    void sealedArchiveHoldsOneFolderPerCategoryWithJsonAndCsv() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("name", "Ada")));
        session.write(ORDERS, Stream.of(row("id", 10), row("id", 11)));

        assertThat(entryNames(session.seal())).containsExactlyInAnyOrder(
                "README.txt", "manifest.json",
                "your-profile/data.json", "your-profile/data.csv",
                "orders-purchases/data.json", "orders-purchases/data.csv");
    }

    @Test
    void jsonKeepsRelatedRecordsNestedAndLabelsTheCategory() throws IOException {
        DataRecord item = row("sku", "book");
        DataRecord order = row("id", 10).withChildren(Map.of("items", List.of(item)));
        ArchiveSession session = session();
        session.write(ORDERS, Stream.of(order));

        JsonNode json = readJson(session.seal(), "orders-purchases/data.json");

        assertThat(json.get("category").asString()).isEqualTo("Orders & purchases");
        assertThat(json.get("records").get(0).get("items").get(0).get("sku").asString()).isEqualTo("book");
    }

    @Test
    void jsonWritesDatesAsIso8601Text() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("createdAt", Timestamp.from(Instant.parse("2026-01-01T10:15:30Z")))));

        JsonNode json = readJson(session.seal(), "your-profile/data.json");

        assertThat(json.get("records").get(0).get("createdAt").asString()).startsWith("2026-01-01T10:15:30");
    }

    @Test
    void manifestDescribesTheArchiveInMachineReadableForm() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("name", "Ada")));
        session.write(ORDERS, Stream.of(row("id", 10), row("id", 11)));

        JsonNode manifest = readJson(session.seal(), "manifest.json");

        assertThat(manifest.get("formatVersion").asInt()).isEqualTo(1);
        assertThat(manifest.get("generatedAt").asString()).isEqualTo("2026-01-01T10:00:00Z");
        assertThat(manifest.get("categories")).hasSize(2);
        assertThat(manifest.get("categories").get(0).get("category").asString()).isEqualTo("Orders & purchases");
        assertThat(manifest.get("categories").get(0).get("records").asInt()).isEqualTo(2);
    }

    @Test
    void readmeExplainsEachCategoryInPlainLanguage() throws IOException {
        ArchiveSession session = session();
        session.write(ORDERS, Stream.of(row("id", 10), row("id", 11)));

        assertThat(readText(session.seal(), "README.txt"))
                .contains("Generated on 2026-01-01T10:00:00Z")
                .contains("orders-purchases/  Orders & purchases (2 records)");
    }

    @Test
    void aRetryCanResumeAnExistingSessionAndRewriteACategory() throws IOException {
        session().write(PROFILE, Stream.of(row("name", "old")));

        ArchiveSession resumed = session();
        resumed.write(ORDERS, Stream.of(row("id", 10)));
        resumed.write(PROFILE, Stream.of(row("name", "Ada")));

        Path zip = resumed.seal();
        assertThat(entryNames(zip)).contains("your-profile/data.json", "orders-purchases/data.json");
        assertThat(readJson(zip, "your-profile/data.json").get("records").get(0).get("name").asString()).isEqualTo("Ada");
    }

    @Test
    void sealingTwiceGivesTheSameEntries() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("name", "Ada")));
        session.seal();

        assertThat(entryNames(session.seal())).hasSize(4);
    }

    @Test
    void aCategoryThatFailsWhileWritingLeavesNothingBehind() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("name", "Ada")));

        assertThatThrownBy(() -> session.write(ORDERS, Stream.of(row("broken", new Object()))))
                .isInstanceOf(RuntimeException.class);

        assertThat(entryNames(session.seal())).noneMatch(name -> name.startsWith("orders-purchases"));
        try (Stream<Path> files = Files.walk(work)) {
            assertThat(files.map(path -> path.getFileName().toString())).noneMatch(name -> name.endsWith(".tmp"));
        }
    }

    @Test
    void aStreamThatFailsWhileReadingLeavesNoCategory() throws IOException {
        ArchiveSession session = session();
        Stream<DataRecord> failing = Stream.of(1).map(value -> {
            throw new IllegalStateException("database down");
        });

        assertThatThrownBy(() -> session.write(ORDERS, failing)).isInstanceOf(IllegalStateException.class);

        assertThat(Files.exists(work.resolve("export-1/content/orders-purchases"))).isFalse();
    }

    @Test
    void releaseDeletesEveryFileOfTheExport() {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("name", "Ada")));
        session.seal();

        session.release();

        assertThat(Files.exists(work.resolve("export-1"))).isFalse();
    }

    @Test
    void releasingAnUntouchedSessionIsHarmless() {
        session().release();

        assertThat(Files.exists(work.resolve("export-1"))).isFalse();
    }

    @Test
    void eachExportHasItsOwnDirectory() {
        ZipArchiveAdapter adapter = new ZipArchiveAdapter(work, CLOCK);
        adapter.open(new ExportId("export-a")).write(PROFILE, Stream.of(row("name", "Ada")));
        adapter.open(new ExportId("export-b")).write(PROFILE, Stream.of(row("name", "Bob")));

        assertThat(work.resolve("export-a/content/your-profile/data.json")).exists();
        assertThat(work.resolve("export-b/content/your-profile/data.json")).exists();
    }

    @Test
    void reportsAnUnwritableWorkDirectory() throws IOException {
        Path file = Files.writeString(work.resolve("not-a-directory"), "x", StandardCharsets.UTF_8);
        ArchiveSession session = new ZipArchiveAdapter(file, CLOCK).open(EXPORT);

        assertThatThrownBy(() -> session.write(PROFILE, Stream.of(row("name", "Ada"))))
                .isInstanceOf(ArchiveException.class);
    }

    @Test
    void attachedFilesAreStoredInTheCategoryFolderAndReferencedByPath() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("avatar", file("me.png", "PNG-BYTES"))));

        Path zip = session.seal();

        assertThat(entryNames(zip)).contains("your-profile/files/me.png");
        assertThat(readText(zip, "your-profile/files/me.png")).isEqualTo("PNG-BYTES");
        assertThat(readJson(zip, "your-profile/data.json").get("records").get(0).get("avatar").asString())
                .isEqualTo("files/me.png");
        assertThat(readText(zip, "your-profile/data.csv")).contains("files/me.png");
    }

    @Test
    void attachedFilesOfNestedRecordsAreStoredToo() throws IOException {
        ArchiveSession session = session();
        DataRecord order = row("id", 1).withChildren(Map.of("documents", List.of(row("file", file("invoice.pdf", "PDF")))));
        session.write(ORDERS, Stream.of(order));

        assertThat(entryNames(session.seal())).contains("orders-purchases/files/invoice.pdf");
    }

    @Test
    void filesWithTheSameNameAreKeptSideBySide() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("file", file("scan.jpg", "one")), row("file", file("SCAN.jpg", "two"))));

        assertThat(entryNames(session.seal())).contains("your-profile/files/scan.jpg", "your-profile/files/SCAN-2.jpg");
    }

    @Test
    void aFileNameCannotEscapeItsFolder() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("file", file("../../evil.txt", "x")), row("file", file("..\\..\\win.txt", "y"))));

        assertThat(entryNames(session.seal())).contains("your-profile/files/evil.txt", "your-profile/files/win.txt")
                .noneMatch(name -> name.contains(".."));
    }

    @Test
    void manifestListsTheAttachedFiles() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("avatar", file("me.png", "x"))));

        JsonNode files = readJson(session.seal(), "manifest.json").get("categories").get(0).get("files");

        assertThat(files).extracting(JsonNode::asString).contains("your-profile/files/me.png");
    }

    @Test
    void aRewrittenCategoryDropsFilesOfThePreviousAttempt() throws IOException {
        ArchiveSession session = session();
        session.write(PROFILE, Stream.of(row("avatar", file("old.png", "x"))));
        session.write(PROFILE, Stream.of(row("avatar", file("new.png", "y"))));

        assertThat(entryNames(session.seal())).contains("your-profile/files/new.png")
                .doesNotContain("your-profile/files/old.png");
    }

    private static BinaryFile file(String name, String text) {
        return new BinaryFile(name, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    private ArchiveSession session() {
        return new ZipArchiveAdapter(work, CLOCK).open(EXPORT);
    }

    private static Category category(String name, String label) {
        return new Category(name, label, DatasetSpec.named(name).source("db").entity(name).matchField("id").build());
    }

    private static DataRecord row(String field, Object value) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put(field, value);
        return DataRecord.of(fields);
    }

    private static List<String> entryNames(Path zip) throws IOException {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            return file.stream().map(ZipEntry::getName).toList();
        }
    }

    private static String readText(Path zip, String entry) throws IOException {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            return new String(file.getInputStream(file.getEntry(entry)).readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static JsonNode readJson(Path zip, String entry) throws IOException {
        return ArchiveJson.MAPPER.readTree(readText(zip, entry));
    }
}
