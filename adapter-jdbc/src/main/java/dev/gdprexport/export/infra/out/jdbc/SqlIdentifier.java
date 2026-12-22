package dev.gdprexport.export.infra.out.jdbc;

import java.util.Arrays;
import java.util.regex.Pattern;

import static java.util.stream.Collectors.joining;

final class SqlIdentifier {

    // Table and column names cannot be bound as SQL parameters, so only plain names are accepted:
    // letters, digits and underscores, not starting with a digit, optionally prefixed by one schema ("shop.orders").
    // Anything else (quotes, spaces, semicolons, comments) is refused so a name can never inject SQL.
    private static final Pattern VALID =Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?");

    private SqlIdentifier() {
    }

    static String quote(String name) {
        if (!VALID.matcher(name).matches()) {
            throw new IllegalArgumentException("'" + name + "' is not a valid table or column name");
        }
        return Arrays.stream(name.split("\\.")).map(part -> '"' + part + '"').collect(joining("."));
    }
}
