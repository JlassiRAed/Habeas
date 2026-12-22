package dev.gdprexport.export.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record DatasetSpec(String name, String source, String entity, String matchField, String parentField,
                          Set<String> excluded, Map<String, String> decrypted, Map<String, String> aliases,
                          List<DatasetSpec> children) {

    public DatasetSpec {
        Require.text(name, "dataset name");
        Require.text(source, "dataset source");
        Require.text(entity, "dataset entity");
        Require.text(matchField, "dataset match field");
        excluded = Set.copyOf(excluded);
        decrypted = Map.copyOf(decrypted);
        aliases = Map.copyOf(aliases);
        children = List.copyOf(children);
        if (children.stream().anyMatch(child -> child.parentField() == null)) {
            throw new IllegalArgumentException("every child dataset needs a parent field");
        }
    }

    public static Builder named(String name) {
        return new Builder(name);
    }

    public static final class Builder {

        private final String name;
        private String source;
        private String entity;
        private String matchField;
        private String parentField;
        private final Set<String> excluded = new LinkedHashSet<>();
        private final Map<String, String> decrypted = new LinkedHashMap<>();
        private final Map<String, String> aliases = new LinkedHashMap<>();
        private final List<DatasetSpec> children = new ArrayList<>();

        private Builder(String name) {
            this.name = name;
        }

        public Builder source(String source) {
            this.source = source;
            return this;
        }

        public Builder entity(String entity) {
            this.entity = entity;
            return this;
        }

        public Builder matchField(String matchField) {
            this.matchField = matchField;
            return this;
        }

        public Builder parentField(String parentField) {
            this.parentField = parentField;
            return this;
        }

        public Builder exclude(String... fields) {
            excluded.addAll(List.of(fields));
            return this;
        }

        public Builder decrypt(String field, String decryptor) {
            decrypted.put(field, decryptor);
            return this;
        }

        public Builder alias(String field, String displayName) {
            aliases.put(field, displayName);
            return this;
        }

        public Builder child(DatasetSpec child) {
            children.add(child);
            return this;
        }

        public DatasetSpec build() {
            return new DatasetSpec(name, source, entity, matchField, parentField, excluded, decrypted, aliases, children);
        }
    }
}
