package dev.gdprexport.export.infra.out.eventstore;

import dev.gdprexport.export.domain.ActiveExportExistsException;
import dev.gdprexport.export.domain.ExportEvent;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.SubjectId;
import dev.gdprexport.export.port.out.ExportEventStorePort;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class JdbcExportEventStore implements ExportEventStorePort {

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS export_events (
                sequence    BIGSERIAL PRIMARY KEY,
                export_id   TEXT NOT NULL,
                type        TEXT NOT NULL,
                occurred_at TIMESTAMPTZ NOT NULL,
                subject_id  TEXT,
                category    TEXT,
                reason      TEXT
            )""";
    private static final String CREATE_EXPORT_INDEX =
            "CREATE INDEX IF NOT EXISTS export_events_export_id ON export_events (export_id)";
    private static final String CREATE_SUBJECT_INDEX =
            "CREATE INDEX IF NOT EXISTS export_events_subject_id ON export_events (subject_id) WHERE subject_id IS NOT NULL";
    private static final String CREATE_ACTIVE_TABLE = """
            CREATE TABLE IF NOT EXISTS active_exports (
                subject_id TEXT PRIMARY KEY,
                export_id  TEXT NOT NULL
            )""";
    private static final String CLAIM_SUBJECT =
            "INSERT INTO active_exports (subject_id, export_id) VALUES (?, ?) ON CONFLICT (subject_id) DO NOTHING";
    private static final String SELECT_ACTIVE = "SELECT export_id FROM active_exports WHERE subject_id = ?";
    private static final String RELEASE_SUBJECT = "DELETE FROM active_exports WHERE export_id = ?";
    private static final String SELECT_COMPLETED_BEFORE = """
            SELECT export_id FROM export_events completed
            WHERE type = 'COMPLETED' AND occurred_at < ?
              AND NOT EXISTS (SELECT 1 FROM export_events expired
                              WHERE expired.export_id = completed.export_id AND expired.type = 'ARCHIVE_EXPIRED')
            ORDER BY sequence""";
    private static final String INSERT = """
            INSERT INTO export_events (export_id, type, occurred_at, subject_id, category, reason)
            VALUES (?, ?, ?, ?, ?, ?)""";
    private static final String SELECT_BY_EXPORT = """
            SELECT export_id, type, occurred_at, subject_id, category, reason
            FROM export_events WHERE export_id = ? ORDER BY sequence""";
    private static final String SELECT_BY_SUBJECT = """
            SELECT export_id FROM export_events WHERE type = 'REQUESTED' AND subject_id = ? ORDER BY sequence""";

    private final DataSource dataSource;

    public JdbcExportEventStore(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void createSchema() {
        execute(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(CREATE_TABLE);
                statement.execute(CREATE_EXPORT_INDEX);
                statement.execute(CREATE_SUBJECT_INDEX);
                statement.execute(CREATE_ACTIVE_TABLE);
            }
        });
    }

    @Override
    public void append(ExportEvent event) {
        Row row = Row.of(event);
        inTransaction(connection -> {
            switch (event) {
                case ExportEvent.Requested requested -> claimSubject(connection, requested);
                case ExportEvent.Completed _, ExportEvent.Failed _ -> releaseSubject(connection, event.exportId());
                default -> { }
            }
            try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
                statement.setString(1, event.exportId().value());
                statement.setString(2, row.type());
                statement.setObject(3, OffsetDateTime.ofInstant(event.at(), ZoneOffset.UTC));
                statement.setString(4, row.subject());
                statement.setString(5, row.category());
                statement.setString(6, row.reason());
                statement.executeUpdate();
            }
        });
    }

    private static void claimSubject(Connection connection, ExportEvent.Requested requested) throws SQLException {
        try (PreparedStatement claim = connection.prepareStatement(CLAIM_SUBJECT)) {
            claim.setString(1, requested.subject().value());
            claim.setString(2, requested.exportId().value());
            if (claim.executeUpdate() == 0) {
                throw new ActiveExportExistsException(activeExportOf(connection, requested.subject()));
            }
        }
    }

    private static ExportId activeExportOf(Connection connection, SubjectId subject) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(SELECT_ACTIVE)) {
            select.setString(1, subject.value());
            try (ResultSet results = select.executeQuery()) {
                results.next();
                return new ExportId(results.getString("export_id"));
            }
        }
    }

    private static void releaseSubject(Connection connection, ExportId exportId) throws SQLException {
        try (PreparedStatement release = connection.prepareStatement(RELEASE_SUBJECT)) {
            release.setString(1, exportId.value());
            release.executeUpdate();
        }
    }

    @Override
    public List<ExportEvent> eventsOf(ExportId exportId) {
        return query(SELECT_BY_EXPORT, exportId.value(), JdbcExportEventStore::eventOf);
    }

    @Override
    public Stream<ExportId> exportsOf(SubjectId subject) {
        return query(SELECT_BY_SUBJECT, subject.value(), results -> new ExportId(results.getString("export_id")))
                .stream();
    }

    @Override
    public Stream<ExportId> completedBefore(Instant cutoff) {
        return query(SELECT_COMPLETED_BEFORE, OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC),
                results -> new ExportId(results.getString("export_id"))).stream();
    }

    private <T> List<T> query(String sql, Object parameter, RowMapper<T> mapper) {
        List<T> rows = new ArrayList<>();
        execute(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, parameter);
                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        rows.add(mapper.map(results));
                    }
                }
            }
        });
        return rows;
    }

    private void execute(SqlAction action) {
        try (Connection connection = dataSource.getConnection()) {
            action.run(connection);
        } catch (SQLException failure) {
            throw new EventStoreException("event store access failed", failure);
        }
    }

    private void inTransaction(SqlAction action) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                action.run(connection);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        } catch (SQLException failure) {
            throw new EventStoreException("event store access failed", failure);
        }
    }

    private static ExportEvent eventOf(ResultSet results) throws SQLException {
        ExportId exportId = new ExportId(results.getString("export_id"));
        Instant at = results.getObject("occurred_at", OffsetDateTime.class).toInstant();
        return switch (results.getString("type")) {
            case "REQUESTED" -> new ExportEvent.Requested(exportId, at, new SubjectId(results.getString("subject_id")));
            case "CATEGORY_EXPORTED" -> new ExportEvent.CategoryExported(exportId, at, results.getString("category"));
            case "CATEGORY_FAILED" ->
                    new ExportEvent.CategoryFailed(exportId, at, results.getString("category"), results.getString("reason"));
            case "COMPLETED" -> new ExportEvent.Completed(exportId, at);
            case "ARCHIVE_ACCESSED" -> new ExportEvent.ArchiveAccessed(exportId, at);
            case "ARCHIVE_EXPIRED" -> new ExportEvent.ArchiveExpired(exportId, at);
            case "FAILED" -> new ExportEvent.Failed(exportId, at, results.getString("reason"));
            case String type -> throw new EventStoreException("unknown event type '" + type + "'");
        };
    }

    private record Row(String type, String subject, String category, String reason) {

        static Row of(ExportEvent event) {
            return switch (event) {
                case ExportEvent.Requested requested -> new Row("REQUESTED", requested.subject().value(), null, null);
                case ExportEvent.CategoryExported done -> new Row("CATEGORY_EXPORTED", null, done.category(), null);
                case ExportEvent.CategoryFailed failure ->
                        new Row("CATEGORY_FAILED", null, failure.category(), failure.reason());
                case ExportEvent.Completed _ -> new Row("COMPLETED", null, null, null);
                case ExportEvent.ArchiveAccessed _ -> new Row("ARCHIVE_ACCESSED", null, null, null);
                case ExportEvent.ArchiveExpired _ -> new Row("ARCHIVE_EXPIRED", null, null, null);
                case ExportEvent.Failed failed -> new Row("FAILED", null, null, failed.reason());
            };
        }
    }

    @FunctionalInterface
    private interface SqlAction {
        void run(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    private interface RowMapper<T> {
        T map(ResultSet results) throws SQLException;
    }
}
