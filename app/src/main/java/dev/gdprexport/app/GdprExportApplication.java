package dev.gdprexport.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ExportProperties.class)
public class GdprExportApplication {

    public static void main(String[] args) {
        SpringApplication.run(GdprExportApplication.class, args);
    }
}
