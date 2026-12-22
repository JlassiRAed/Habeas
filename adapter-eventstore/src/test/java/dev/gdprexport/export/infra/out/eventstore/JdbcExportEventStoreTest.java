package dev.gdprexport.export.infra.out.eventstore;

import dev.gdprexport.export.domain.ActiveExportExistsException;
import dev.gdprexport.export.domain.ExportEvent;
import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.SubjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class JdbcExportEventStoreTest {

    private static final Instant AT = Instant.parse("2026-01-01T10:15:30Z");
    private static final ExportId EXPORT = new ExportId("export-1");
    private static final SubjectId SUBJECT = new SubjectId("user-1");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    private PGSimpleDataSource dataSource;
    private JdbcExportEventStore store;

    @BeforeEach
    void createEmptyStore() throws SQLException {
        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        run("DROP TABLE IF EXISTS export_events");
        run("DROP TABLE IF EXISTS active_exports");
        store = new JdbcExportEventStore(dataSource);
        store.createSchema();
    }

    @Test
    void readsBackEveryKindOfEventInTheOrderItWasAppended() {
        List<ExportEvent> events = List.of(
                new ExportEvent.Requested(EXPORT, AT, SUBJECT),
                new ExportEvent.CategoryFailed(EXPORT, AT, "orders", "IllegalStateException"),
                new ExportEvent.CategoryExported(EXPORT, AT, "orders"),
                new ExportEvent.Completed(EXPORT, AT),
                new ExportEvent.ArchiveAccessed(EXPORT, AT),
                new ExportEvent.ArchiveExpired(EXPORT, AT),
                new ExportEvent.Failed(EXPORT, AT, "RETRIES_EXHAUSTED"));
        events.forEach(store::append);

        assertThat(store.eventsOf(EXPORT)).containsExactlyElementsOf(events);
    }

    @Test
    void eventsOfOneExportAreNotMixedWithAnother() {
        store.append(new ExportEvent.Requested(EXPORT, AT, SUBJECT));
        store.append(new ExportEvent.Requested(new ExportId("export-2"), AT, new SubjectId("user-2")));

        assertThat(store.eventsOf(EXPORT)).hasSize(1);
        assertThat(store.eventsOf(new ExportId("missing"))).isEmpty();
    }

    @Test
    void findsTheExportsOfASubject() {
        store.append(new ExportEvent.Requested(EXPORT, AT, SUBJECT));
        store.append(new ExportEvent.CategoryExported(EXPORT, AT, "profile"));
        store.append(new ExportEvent.Completed(EXPORT, AT));
        store.append(new ExportEvent.Requested(new ExportId("export-2"), AT, new SubjectId("user-2")));
        store.append(new ExportEvent.Requested(new ExportId("export-3"), AT, SUBJECT));

        assertThat(store.exportsOf(SUBJECT)).containsExactly(EXPORT, new ExportId("export-3"));
    }

    @Test
    void refusesASecondActiveExportForTheSameSubjectAndNamesTheExistingOne() {
        store.append(new ExportEvent.Requested(EXPORT, AT, SUBJECT));

        assertThatThrownBy(() -> store.append(new ExportEvent.Requested(new ExportId("export-2"), AT, SUBJECT)))
                .isInstanceOfSatisfying(ActiveExportExistsException.class,
                        refused -> assertThat(refused.existing()).isEqualTo(EXPORT));
        assertThat(store.eventsOf(new ExportId("export-2"))).isEmpty();
    }

    @Test
    void allowsANewExportOnceTheActiveOneCompletedOrFailed() {
        store.append(new ExportEvent.Requested(EXPORT, AT, SUBJECT));
        store.append(new ExportEvent.Failed(EXPORT, AT, "RETRIES_EXHAUSTED"));
        store.append(new ExportEvent.Requested(new ExportId("export-2"), AT, SUBJECT));
        store.append(new ExportEvent.Completed(new ExportId("export-2"), AT));

        store.append(new ExportEvent.Requested(new ExportId("export-3"), AT, SUBJECT));

        assertThat(store.eventsOf(new ExportId("export-3"))).hasSize(1);
    }

    @Test
    void onlyOneOfManyConcurrentRequestsForASubjectWins() throws Exception {
        int requests = 8;
        var pool = java.util.concurrent.Executors.newFixedThreadPool(requests);
        try {
            var attempts = java.util.stream.IntStream.range(0, requests)
                    .mapToObj(index -> pool.submit(() -> {
                        try {
                            store.append(new ExportEvent.Requested(new ExportId("race-" + index), AT, SUBJECT));
                            return true;
                        } catch (ActiveExportExistsException refused) {
                            return false;
                        }
                    })).toList();
            long winners = 0;
            for (var attempt : attempts) {
                winners += attempt.get() ? 1 : 0;
            }
            assertThat(winners).isEqualTo(1);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void findsTheExportsCompletedBeforeTheCutoffThatAreNotExpiredYet() {
        ExportId old = new ExportId("old");
        ExportId expired = new ExportId("expired");
        ExportId recent = new ExportId("recent");
        store.append(new ExportEvent.Completed(old, AT));
        store.append(new ExportEvent.Completed(expired, AT));
        store.append(new ExportEvent.ArchiveExpired(expired, AT));
        store.append(new ExportEvent.Completed(recent, AT.plusSeconds(60)));
        store.append(new ExportEvent.Failed(new ExportId("failed"), AT, "RETRIES_EXHAUSTED"));

        assertThat(store.completedBefore(AT.plusSeconds(1))).containsExactly(old);
    }

    @Test
    void creatingTheSchemaTwiceKeepsTheEvents() {
        store.append(new ExportEvent.Requested(EXPORT, AT, SUBJECT));

        store.createSchema();

        assertThat(store.eventsOf(EXPORT)).hasSize(1);
    }

    @Test
    void rejectsARowWithAnUnknownType() throws SQLException {
        run("INSERT INTO export_events (export_id, type, occurred_at) VALUES ('export-1', 'MYSTERY', now())");

        assertThatThrownBy(() -> store.eventsOf(EXPORT))
                .isInstanceOf(EventStoreException.class)
                .hasMessageContaining("MYSTERY");
    }

    @Test
    void wrapsDatabaseFailures() throws SQLException {
        run("DROP TABLE export_events");

        assertThatThrownBy(() -> store.append(new ExportEvent.Completed(EXPORT, AT)))
                .isInstanceOf(EventStoreException.class)
                .hasCauseInstanceOf(SQLException.class);
    }

    private void run(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
