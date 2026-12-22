package dev.gdprexport.export.infra.in.rest;

import dev.gdprexport.export.domain.ExportState;
import dev.gdprexport.export.domain.ExportStatus;

import java.util.List;

public record ExportView(String exportId, ExportStatus status, List<String> exportedCategories,
                         List<String> failedCategories) {

    static ExportView of(ExportState state) {
        return new ExportView(state.exportId().value(), state.status(),
                state.exported().stream().sorted().toList(),
                state.failedAttempts().keySet().stream().filter(category -> !state.hasExported(category)).sorted().toList());
    }
}
