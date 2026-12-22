package dev.gdprexport.export.infra.out.archive;

import dev.gdprexport.export.domain.DataRecord;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.stream.Collectors.joining;

final class Csv {

    private static final String LINE_BREAK = "\r\n";

    private Csv() {
    }

    static String render(List<DataRecord> rows) {
        List<String> columns = rows.stream().flatMap(row -> row.fields().keySet().stream()).distinct().toList();
        Stream<String> header = Stream.of(line(columns.stream()));
        Stream<String> body = rows.stream()
                .map(row -> line(columns.stream().map(column -> text(row.get(column)))));
        return Stream.concat(header, body).collect(joining(LINE_BREAK, "", LINE_BREAK));
    }

    private static String line(Stream<String> cells) {
        return cells.map(Csv::escape).collect(joining(","));
    }

    private static String text(Object value) {
        return switch (value) {
            case null -> "";
            case Map<?, ?> map -> map.entrySet().stream()
                    .map(entry -> entry.getKey() + ": " + text(entry.getValue())).collect(joining("; "));
            case Collection<?> items -> items.stream().map(Csv::text).collect(joining(", "));
            default -> ArchiveJson.MAPPER.convertValue(value, String.class);
        };
    }

    private static String escape(String cell) {
        boolean needsQuotes = cell.contains(",") || cell.contains("\"") || cell.contains("\n") || cell.contains("\r");
        return needsQuotes ? '"' + cell.replace("\"", "\"\"") + '"' : cell;
    }
}
