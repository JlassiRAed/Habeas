package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.DataRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CsvTest {

    @Test
    void writesAHeaderThenOneLinePerRecord() {
        String csv = Csv.render(List.of(row("id", 1, "name", "Ada"), row("id", 2, "name", "Bob")));

        assertThat(csv).isEqualTo("id,name\r\n1,Ada\r\n2,Bob\r\n");
    }

    @Test
    void quotesCellsThatContainSeparatorsQuotesOrLineBreaks() {
        String csv = Csv.render(List.of(row("note", "a,b", "quote", "say \"hi\"", "lines", "x\ny")));

        assertThat(csv).isEqualTo("note,quote,lines\r\n\"a,b\",\"say \"\"hi\"\"\",\"x\ny\"\r\n");
    }

    @Test
    void usesTheUnionOfColumnsAndLeavesMissingAndNullCellsEmpty() {
        Map<String, Object> withNull = new LinkedHashMap<>();
        withNull.put("id", 2);
        withNull.put("nickname", null);

        String csv = Csv.render(List.of(row("id", 1), DataRecord.of(withNull)));

        assertThat(csv).isEqualTo("id,nickname\r\n1,\r\n2,\r\n");
    }

    @Test
    void rendersCommonDatabaseTypesAsPlainText() {
        UUID uuid = UUID.fromString("2f6c1b52-5d5c-4d57-9a53-0e6f9d3c1a11");
        Timestamp createdAt = Timestamp.from(Instant.parse("2026-01-01T10:15:30Z"));

        String csv = Csv.render(List.of(row("price", new BigDecimal("12.50"), "active", true, "ref", uuid, "at", createdAt)));

        assertThat(csv).isEqualTo("price,active,ref,at\r\n12.50,true,2f6c1b52-5d5c-4d57-9a53-0e6f9d3c1a11,2026-01-01T10:15:30.000Z\r\n");
    }

    @Test
    void flattensNestedStructuresIntoReadableText() {
        String csv = Csv.render(List.of(row("address", Map.of("city", "London"), "interests", List.of("music", "chess"))));

        assertThat(csv).isEqualTo("address,interests\r\ncity: London,\"music, chess\"\r\n");
    }

    @Test
    void writesOnlyTheHeaderWhenThereAreNoRecords() {
        assertThat(Csv.render(List.of())).isEqualTo("\r\n");
    }

    private static DataRecord row(Object... pairs) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            fields.put((String) pairs[i], pairs[i + 1]);
        }
        return DataRecord.of(fields);
    }
}
