package dev.gdprexport.export.infra.out.filesystem;

import dev.gdprexport.export.domain.BinaryFile;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.domain.FetchException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class FilesystemFetchAdapterTest {

    @TempDir
    Path root;

    private FilesystemFetchAdapter adapter;

    @BeforeEach
    void createFiles() throws IOException {
        write("avatars/42/me.png", "png-of-42");
        write("avatars/420/other.png", "png-of-420");
        write("documents/42/contracts/2025.pdf", "pdf");
        write("documents/42/id.txt", "id");
        write("secret.txt", "outside every subject folder");
        adapter = new FilesystemFetchAdapter("disk", root);
    }

    private void write(String relative, String content) throws IOException {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static DatasetSpec dataset(String entity) {
        return DatasetSpec.named("files").source("disk").entity(entity).matchField("userId").build();
    }

    private static List<String> namesOf(Stream<DataRecord> records) {
        return records.map(record -> ((BinaryFile) record.get("file")).fileName()).toList();
    }

    @Test
    void supportsOnlyItsOwnSource() {
        assertThat(adapter.supports("disk")).isTrue();
        assertThat(adapter.supports("shop")).isFalse();
    }

    @Test
    void fetchesTheFilesOfTheSubjectWithTheirContentSizeAndDate() throws IOException {
        List<DataRecord> records = adapter.fetch(dataset("avatars/{userId}/"), "42").toList();

        assertThat(records).singleElement().satisfies(record -> {
            assertThat(record.get("size")).isEqualTo(9L);
            assertThat(record.get("lastModified")).isNotNull();
        });
        try (var in = ((BinaryFile) records.getFirst().get("file")).content().open()) {
            assertThat(new String(in.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("png-of-42");
        }
    }

    @Test
    void keepsSubFoldersInTheFileNamesAndSortsThem() {
        assertThat(namesOf(adapter.fetch(dataset("documents/{userId}/"), "42")))
                .containsExactly("contracts/2025.pdf", "id.txt");
    }

    @Test
    void doesNotReturnTheFilesOfAnotherSubjectWhoseIdStartsTheSame() {
        assertThat(namesOf(adapter.fetch(dataset("avatars/{userId}"), "42"))).containsExactly("me.png");
    }

    @Test
    void returnsNothingWhenTheSubjectHasNoFolder() {
        assertThat(adapter.fetch(dataset("avatars/{userId}/"), "7")).isEmpty();
    }

    @Test
    void refusesAnEntityThatPointsOutsideTheRoot() {
        assertThatThrownBy(() -> adapter.fetch(dataset("../{userId}/"), "42"))
                .isInstanceOf(FetchException.class).hasMessageContaining("outside");
    }

    @Test
    void refusesASubjectIdThatCouldEscapeItsFolder() {
        assertThatThrownBy(() -> adapter.fetch(dataset("avatars/{userId}/"), "../.."))
                .isInstanceOf(FetchException.class);
    }

    @Test
    void ignoresSymbolicLinksSoTheyCannotLeakFilesFromElsewhere() throws IOException {
        try {
            Files.createSymbolicLink(root.resolve("avatars/42/leak.txt"), root.resolve("secret.txt"));
        } catch (UnsupportedOperationException | IOException | SecurityException unsupported) {
            assumeTrue(false, "symbolic links are not available here");
        }

        assertThat(namesOf(adapter.fetch(dataset("avatars/{userId}/"), "42"))).containsExactly("me.png");
    }
}
