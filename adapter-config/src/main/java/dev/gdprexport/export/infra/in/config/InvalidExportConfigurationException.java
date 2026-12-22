package dev.gdprexport.export.infra.in.config;

public class InvalidExportConfigurationException extends RuntimeException {

    public InvalidExportConfigurationException(String message) {
        super(message);
    }
}
