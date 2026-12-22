package dev.gdprexport.export.infra.in.config;

import dev.gdprexport.export.domain.ExportDefinition;

import java.util.List;

public record ExportConfiguration(List<SourceSettings> sources, List<DecryptorSettings> decryptors,
                                  ExportDefinition definition) {

    public ExportConfiguration {
        sources = List.copyOf(sources);
        decryptors = List.copyOf(decryptors);
    }
}
