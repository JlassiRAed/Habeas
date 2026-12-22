package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentifiersTest {

    @Test
    void subjectIdRejectsBlankValue() {
        assertThatThrownBy(() -> new SubjectId(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exportIdRejectsNullValue() {
        assertThatThrownBy(() -> new ExportId(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void randomExportIdsAreDistinct() {
        assertThat(ExportId.random()).isNotEqualTo(ExportId.random());
    }
}
