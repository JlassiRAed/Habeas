package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SubjectFolderTest {

    private static DatasetSpec dataset(String entity) {
        return DatasetSpec.named("files").source("disk").entity(entity).matchField("userId").build();
    }

    @Test
    void replacesThePlaceholderWithTheSubjectId() {
        assertThat(SubjectFolder.of(dataset("documents/{userId}/scans"), "42")).isEqualTo("documents/42/scans/");
    }

    @Test
    void alwaysEndsWithASeparatorSoOneIdCannotMatchAnotherIdStartingTheSame() {
        assertThat(SubjectFolder.of(dataset("avatars/{userId}"), 42)).isEqualTo("avatars/42/");
    }

    @Test
    void refusesAnEntityWithoutThePlaceholderBecauseItWouldExposeEveryonesFiles() {
        assertThatThrownBy(() -> SubjectFolder.of(dataset("avatars/"), "42"))
                .isInstanceOf(FetchException.class).hasMessageContaining("{userId}");
    }

    @Test
    void refusesASubjectIdThatCouldEscapeItsFolder() {
        Stream.of("42/../43", "..", "a/b", "a\\b", " ").forEach(dangerous ->
                assertThatThrownBy(() -> SubjectFolder.of(dataset("avatars/{userId}/"), dangerous))
                        .isInstanceOf(FetchException.class).hasMessageContaining("storage path"));
    }
}
