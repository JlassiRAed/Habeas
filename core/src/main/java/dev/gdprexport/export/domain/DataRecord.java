package dev.gdprexport.export.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record DataRecord(Map<String, Object> fields, Map<String, List<DataRecord>> children) {

    public DataRecord {
        fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
        children = Collections.unmodifiableMap(new LinkedHashMap<>(children));
    }

    public static DataRecord of(Map<String, Object> fields) {
        return new DataRecord(fields, Map.of());
    }

    public Object get(String field) {
        return fields.get(field);
    }

    public DataRecord withChildren(Map<String, List<DataRecord>> children) {
        return new DataRecord(fields, children);
    }

    public DataRecord present(Set<String> excluded, Map<String, String> aliases) {
        Map<String, Object> shown = fields.entrySet().stream()
                .filter(field -> !excluded.contains(field.getKey()))
                .collect(LinkedHashMap::new,
                        (map, field) -> map.put(aliases.getOrDefault(field.getKey(), field.getKey()), field.getValue()),
                        Map::putAll);
        return new DataRecord(shown, children);
    }
}
