package dev.gdprexport.app;

import dev.gdprexport.export.domain.ArchiveAccessService;
import dev.gdprexport.export.domain.DatasetExtractor;
import dev.gdprexport.export.domain.ExpireArchivesService;
import dev.gdprexport.export.domain.ExportArchiver;
import dev.gdprexport.export.domain.ExportDefinition;
import dev.gdprexport.export.domain.GetExportStatusService;
import dev.gdprexport.export.domain.RequestExportService;
import dev.gdprexport.export.domain.RetryPolicy;
import dev.gdprexport.export.domain.RunExportService;
import dev.gdprexport.export.infra.in.config.ExportConfiguration;
import dev.gdprexport.export.port.out.ArchiveStoragePort;
import dev.gdprexport.export.port.out.ExportEventStorePort;
import dev.gdprexport.export.port.out.ScheduleExportPort;
import dev.gdprexport.export.port.out.WriteArchivePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class DomainConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    RetryPolicy retryPolicy(ExportProperties properties,
                            @Value("${jobrunr.jobs.default-number-of-retries}") int jobRunrRetries) {
        if (jobRunrRetries < properties.maxAttempts()) {
            throw new IllegalStateException("jobrunr.jobs.default-number-of-retries (" + jobRunrRetries
                    + ") must be at least export.max-attempts (" + properties.maxAttempts()
                    + "), otherwise jobs are abandoned before an export can be marked as failed");
        }
        return new RetryPolicy(properties.maxAttempts());
    }

    @Bean
    ExportDefinition exportDefinition(ExportConfiguration configuration) {
        return configuration.definition();
    }

    @Bean
    FetchAdapterFactory fetchAdapterFactory() {
        return new FetchAdapterFactory();
    }

    @Bean
    DatasetExtractor datasetExtractor(ExportConfiguration configuration, FetchAdapterFactory fetchAdapters) {
        return new DatasetExtractor(fetchAdapters.create(configuration.sources()),
                new DecryptorFactory().create(configuration.decryptors()));
    }

    @Bean
    ExportArchiver exportArchiver(WriteArchivePort archives, ArchiveStoragePort storage) {
        return new ExportArchiver(archives, storage);
    }

    @Bean
    RequestExportService requestExport(ExportEventStorePort events, ScheduleExportPort scheduler, Clock clock) {
        return new RequestExportService(events, scheduler, clock);
    }

    @Bean
    RunExportService runExport(ExportEventStorePort events, DatasetExtractor extractor, ExportArchiver archiver,
                               ExportDefinition definition, RetryPolicy retryPolicy, Clock clock) {
        return new RunExportService(events, extractor, archiver, definition, retryPolicy, clock);
    }

    @Bean
    GetExportStatusService getExportStatus(ExportEventStorePort events) {
        return new GetExportStatusService(events);
    }

    @Bean
    ExpireArchivesService expireArchives(ExportEventStorePort events, ArchiveStoragePort storage,
                                         ExportProperties properties, Clock clock) {
        return new ExpireArchivesService(events, storage, properties.retention(), clock);
    }

    @Bean
    ArchiveAccessService archiveAccess(ExportEventStorePort events, ArchiveStoragePort storage,
                                       ExportProperties properties, Clock clock) {
        return new ArchiveAccessService(events, storage, properties.linkValidity(), clock);
    }
}
