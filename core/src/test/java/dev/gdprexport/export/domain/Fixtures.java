package dev.gdprexport.export.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Map;

final class Fixtures {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    static final Instant NOW = CLOCK.instant();
    static final SubjectId SUBJECT = new SubjectId("user-1");

    private Fixtures() {
    }

    static DatasetSpec dataset(String name) {
        return DatasetSpec.named(name).source("db").entity(name).matchField("user_id").build();
    }

    static Category category(String name) {
        return new Category(name, name.toUpperCase(), dataset(name));
    }

    static ExportDefinition definition(String... names) {
        return new ExportDefinition(Arrays.stream(names).map(Fixtures::category).toList());
    }

    static DataRecord row(String field, Object value) {
        return DataRecord.of(Map.of(field, value));
    }
}
