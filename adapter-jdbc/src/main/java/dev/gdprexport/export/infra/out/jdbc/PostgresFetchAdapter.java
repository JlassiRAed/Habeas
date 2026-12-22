package dev.gdprexport.export.infra.out.jdbc;

import dev.gdprexport.export.domain.FetchException;
import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.port.out.FetchDatasetPort;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class PostgresFetchAdapter implements FetchDatasetPort {

    private final String source;
    private final DataSource dataSource;

    public PostgresFetchAdapter(String source, DataSource dataSource) {
        this.source = source;
        this.dataSource = dataSource;
    }

    @Override
    public boolean supports(String source) {
        return this.source.equals(source);
    }

    @Override
    public Stream<DataRecord> fetch(DatasetSpec dataset, Object key) {
        String sql = "SELECT * FROM " + SqlIdentifier.quote(dataset.entity())
                + " WHERE " + SqlIdentifier.quote(dataset.matchField()) + " = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, key);
            try (ResultSet rows = statement.executeQuery()) {
                return read(rows).stream();
            }
        } catch (SQLException failure) {
            throw new FetchException(dataset.name(), failure);
        }
    }

    private static void bind(PreparedStatement statement, Object key) throws SQLException {
        if (key instanceof String text) {
            statement.setObject(1, text, Types.OTHER);
        } else {
            statement.setObject(1, key);
        }
    }

    private static List<DataRecord> read(ResultSet rows) throws SQLException {
        ResultSetMetaData columns = rows.getMetaData();
        List<DataRecord> records = new ArrayList<>();
        while (rows.next()) {
            Map<String, Object> fields = new LinkedHashMap<>();
            for (int column = 1; column <= columns.getColumnCount(); column++) {
                fields.put(columns.getColumnLabel(column), rows.getObject(column));
            }
            records.add(DataRecord.of(fields));
        }
        return records;
    }
}
