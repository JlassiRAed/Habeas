package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.in.RunExportUseCase;
import dev.gdprexport.export.port.out.ArchiveSession;
import dev.gdprexport.export.port.out.ExportEventStorePort;

import java.time.Clock;
import java.util.List;

public class RunExportService implements RunExportUseCase {

    private static final String RETRIES_EXHAUSTED = "RETRIES_EXHAUSTED";

    private final ExportEventStorePort events;
    private final DatasetExtractor extractor;
    private final ExportArchiver archiver;
    private final ExportDefinition definition;
    private final RetryPolicy retryPolicy;
    private final Clock clock;

    public RunExportService(ExportEventStorePort events, DatasetExtractor extractor, ExportArchiver archiver,
                            ExportDefinition definition, RetryPolicy retryPolicy, Clock clock) {
        this.events = events;
        this.extractor = extractor;
        this.archiver = archiver;
        this.definition = definition;
        this.retryPolicy = retryPolicy;
        this.clock = clock;
    }

    @Override
    public void run(ExportId exportId) {
        ExportState state = stateOf(exportId);
        if (!state.isActive()) {
            return;
        }
        ArchiveSession session = archiver.open(exportId);
        definition.categories().stream()
                .filter(category -> !state.hasExported(category.name()))
                .forEach(category -> export(state, session, category));
        conclude(exportId, session);
    }

    private void export(ExportState state, ArchiveSession session, Category category) {
        try {
            session.write(category, extractor.extract(category.root(), state.subject().value()));
            record(new ExportEvent.CategoryExported(state.exportId(), clock.instant(), category.name()));
        } catch (RuntimeException failure) {
            record(new ExportEvent.CategoryFailed(state.exportId(), clock.instant(), category.name(),
                    failure.getClass().getSimpleName()));
        }
    }

    private void conclude(ExportId exportId, ArchiveSession session) {
        ExportState state = stateOf(exportId);
        if (state.hasExportedAll(definition)) {
            archiver.publish(exportId, session);
            record(new ExportEvent.Completed(exportId, clock.instant()));
        } else if (retryPolicy.isExhaustedBy(state)) {
            archiver.abandon(session);
            record(new ExportEvent.Failed(exportId, clock.instant(), RETRIES_EXHAUSTED));
        } else {
            throw new ExportIncompleteException(exportId);
        }
    }

    private ExportState stateOf(ExportId exportId) {
        List<ExportEvent> history = events.eventsOf(exportId);
        if (history.isEmpty()) {
            throw new UnknownExportException(exportId);
        }
        return ExportState.replay(history);
    }

    private void record(ExportEvent event) {
        events.append(event);
    }
}
