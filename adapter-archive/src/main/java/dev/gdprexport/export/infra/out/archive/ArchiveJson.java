package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.DataRecord;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ArchiveJson {

    static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(SerializationFeature.INDENT_OUTPUT, SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .build();

    private ArchiveJson() {
    }

    static Map<String, Object> asMap(DataRecord record) {
        Map<String, Object> json = new LinkedHashMap<>(record.fields());
        record.children().forEach((name, rows) -> json.put(name, rows.stream().map(ArchiveJson::asMap).toList()));
        return json;
    }

    record CategoryFile(String category, List<Map<String, Object>> records) {
    }

    record Manifest(int formatVersion, Instant generatedAt, List<ManifestCategory> categories) {
    }

    record ManifestCategory(String category, int records, List<String> files) {
    }
}
