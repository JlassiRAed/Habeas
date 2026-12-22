package dev.gdprexport.export.port.out;

import dev.gdprexport.export.domain.Category;
import dev.gdprexport.export.domain.DataRecord;

import java.nio.file.Path;
import java.util.stream.Stream;

public interface ArchiveSession {

    void write(Category category, Stream<DataRecord> records);

    Path seal();

    void release();
}
