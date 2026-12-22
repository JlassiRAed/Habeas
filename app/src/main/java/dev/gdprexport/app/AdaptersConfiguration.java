package dev.gdprexport.app;

import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import dev.gdprexport.export.domain.ExportDefinition;
import dev.gdprexport.export.infra.in.config.ExportConfiguration;
import dev.gdprexport.export.infra.in.config.ExportConfigurationParser;
import dev.gdprexport.export.infra.out.archive.ZipArchiveAdapter;
import dev.gdprexport.export.infra.out.eventstore.JdbcExportEventStore;
import dev.gdprexport.export.infra.out.jobrunr.ArchiveExpiryScheduler;
import dev.gdprexport.export.infra.out.jobrunr.ExpireArchivesJobHandler;
import dev.gdprexport.export.infra.out.jobrunr.JobRunrScheduleAdapter;
import dev.gdprexport.export.infra.out.jobrunr.RunExportJobHandler;
import dev.gdprexport.export.infra.out.storage.AzureBlobArchiveStorage;
import dev.gdprexport.export.port.in.ExpireArchivesUseCase;
import dev.gdprexport.export.port.in.RunExportUseCase;
import org.jobrunr.scheduling.JobRequestScheduler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.time.Clock;

@Configuration
class AdaptersConfiguration {

    @Bean
    ExportConfiguration exportConfiguration(ExportProperties properties) {
        return new ExportConfigurationParser(System::getenv).parse(properties.configFile());
    }

    @Bean(initMethod = "createSchema")
    JdbcExportEventStore eventStore(DataSource dataSource) {
        return new JdbcExportEventStore(dataSource);
    }

    @Bean
    ZipArchiveAdapter archiveWriter(ExportProperties properties, Clock clock) {
        return new ZipArchiveAdapter(properties.workDirectory(), clock);
    }

    @Bean(initMethod = "createContainer")
    AzureBlobArchiveStorage archiveStorage(ExportProperties properties, Clock clock) {
        BlobContainerClient container = new BlobServiceClientBuilder()
                .connectionString(properties.azure().connectionString())
                .buildClient()
                .getBlobContainerClient(properties.azure().container());
        return new AzureBlobArchiveStorage(container, clock);
    }

    @Bean
    JobRunrScheduleAdapter exportScheduler(JobRequestScheduler scheduler) {
        return new JobRunrScheduleAdapter(scheduler);
    }

    @Bean
    ExpireArchivesJobHandler expireArchivesJobHandler(ExpireArchivesUseCase expireArchives) {
        return new ExpireArchivesJobHandler(expireArchives);
    }

    @Bean(initMethod = "register")
    ArchiveExpiryScheduler archiveExpiryScheduler(JobRequestScheduler scheduler, ExportProperties properties) {
        return new ArchiveExpiryScheduler(scheduler, properties.expirySchedule());
    }

    @Bean
    RunExportJobHandler runExportJobHandler(RunExportUseCase runExport) {
        return new RunExportJobHandler(runExport);
    }
}
