package dev.gdprexport.export.domain;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DataRecordTest {

    private final Map<String, Object> fields = orderedFields();

    @Test
    void presentDropsExcludedFieldsAndRenamesAliasedOnes() {
        DataRecord shown = DataRecord.of(fields).present(Set.of("password_hash"), Map.of("email", "emailAddress"));

        assertThat(shown.fields().keySet()).containsExactly("id", "emailAddress", "nickname");
        assertThat(shown.fields()).containsEntry("emailAddress", "a@b.c").containsEntry("nickname", null);
    }

    @Test
    void presentKeepsChildren() {
        DataRecord child = Fixtures.row("sku", "x");
        DataRecord parent = DataRecord.of(fields).withChildren(Map.of("items", List.of(child)));

        assertThat(parent.present(Set.of("id"), Map.of()).children()).containsEntry("items", List.of(child));
    }

    @Test
    void getReturnsTheRawFieldValue() {
        assertThat(DataRecord.of(fields).get("id")).isEqualTo(7);
    }

    @Test
    void recordIsImmutable() {
        DataRecord record = DataRecord.of(fields);
        fields.put("late", 1);

        assertThat(record.fields()).doesNotContainKey("late");
    }

    private static Map<String, Object> orderedFields() {
        Map<String, Object> ordered = new LinkedHashMap<>();
        ordered.put("id", 7);
        ordered.put("email", "a@b.c");
        ordered.put("password_hash", "secret");
        ordered.put("nickname", null);
        return ordered;
    }
}
