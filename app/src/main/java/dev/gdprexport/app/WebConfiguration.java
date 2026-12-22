package dev.gdprexport.app;

import dev.gdprexport.export.infra.in.rest.ApiExceptionHandler;
import dev.gdprexport.export.infra.in.rest.ApiKeyInterceptor;
import dev.gdprexport.export.infra.in.rest.ExportController;
import dev.gdprexport.export.port.in.CreateDownloadLinkUseCase;
import dev.gdprexport.export.port.in.DownloadArchiveUseCase;
import dev.gdprexport.export.port.in.GetExportStatusUseCase;
import dev.gdprexport.export.port.in.RequestExportUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfiguration implements WebMvcConfigurer {

    private final ExportProperties properties;

    WebConfiguration(ExportProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ApiKeyInterceptor(properties.apiKey())).addPathPatterns("/exports/**");
    }

    @Bean
    ExportController exportController(RequestExportUseCase requestExport, GetExportStatusUseCase exportStatus,
                                      DownloadArchiveUseCase downloadArchive,
                                      CreateDownloadLinkUseCase createDownloadLink) {
        return new ExportController(requestExport, exportStatus, downloadArchive, createDownloadLink);
    }

    @Bean
    ApiExceptionHandler apiExceptionHandler() {
        return new ApiExceptionHandler();
    }
}
