package dev.gdprexport.export.infra.out.jobrunr;

import dev.gdprexport.export.domain.ExportId;
import dev.gdprexport.export.domain.ExportIncompleteException;
import dev.gdprexport.export.port.in.RunExportUseCase;
import org.jobrunr.configuration.JobRunr;
import org.jobrunr.server.JobActivator;
import org.jobrunr.jobs.filters.RetryFilter;
import org.jobrunr.storage.sql.common.SqlStorageProviderFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.jobrunr.server.BackgroundJobServerConfiguration.usingStandardBackgroundJobServerConfiguration;

@Testcontainers
class JobRunrIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    private static final List<ExportId> RUNS = new CopyOnWriteArrayList<>();
    private static final Map<ExportId, Integer> INCOMPLETE_RUNS_TO_SIMULATE = new ConcurrentHashMap<>();

    private static final AtomicInteger EXPIRY_RUNS = new AtomicInteger();

    private static JobRunrScheduleAdapter adapter;

    @BeforeAll
    static void startJobRunr() {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        RunExportUseCase useCase = JobRunrIntegrationTest::simulatedRun;
        var handlers = new HandlerActivator(new RunExportJobHandler(useCase),
                new ExpireArchivesJobHandler(EXPIRY_RUNS::incrementAndGet));
        var jobRunr = JobRunr.configure()
                .useJobActivator(handlers)
                .useStorageProvider(SqlStorageProviderFactory.using(dataSource))
                .withJobFilter(new RetryFilter(3, 1))
                .useBackgroundJobServer(usingStandardBackgroundJobServerConfiguration()
                        .andPollInterval(Duration.ofSeconds(5)))
                .initialize();
        adapter = new JobRunrScheduleAdapter(jobRunr.getJobRequestScheduler());
        new ArchiveExpiryScheduler(jobRunr.getJobRequestScheduler(), "*/5 * * * * *").register();
    }

    @AfterAll
    static void stopJobRunr() {
        JobRunr.destroy();
    }

    @Test
    void anExportIsRunInTheBackground() {
        ExportId exportId = new ExportId("background-export");

        adapter.schedule(exportId);

        await().atMost(Duration.ofSeconds(60)).untilAsserted(() -> assertThat(RUNS).contains(exportId));
    }

    @Test
    void anIncompleteExportIsRetriedUntilItCompletes() {
        ExportId exportId = new ExportId("retried-export");
        INCOMPLETE_RUNS_TO_SIMULATE.put(exportId, 2);

        adapter.schedule(exportId);

        await().atMost(Duration.ofSeconds(120)).untilAsserted(() ->
                assertThat(RUNS.stream().filter(exportId::equals).count()).isEqualTo(3));
    }

    @Test
    void theArchiveExpiryRunsOnItsRecurringSchedule() {
        await().atMost(Duration.ofSeconds(60)).untilAsserted(() -> assertThat(EXPIRY_RUNS.get()).isGreaterThanOrEqualTo(2));
    }

    private static void simulatedRun(ExportId exportId) {
        RUNS.add(exportId);
        if (INCOMPLETE_RUNS_TO_SIMULATE.merge(exportId, -1, Integer::sum) >= 0) {
            throw new ExportIncompleteException(exportId);
        }
    }

    private record HandlerActivator(RunExportJobHandler runExport, ExpireArchivesJobHandler expireArchives)
            implements JobActivator {

        @Override
        public <T> T activateJob(Class<T> type) {
            return type.cast(type == ExpireArchivesJobHandler.class ? expireArchives : runExport);
        }
    }
}
