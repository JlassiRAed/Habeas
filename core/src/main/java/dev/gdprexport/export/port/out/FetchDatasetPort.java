package dev.gdprexport.export.port.out;

import dev.gdprexport.export.domain.DataRecord;
import dev.gdprexport.export.domain.DatasetSpec;

import java.util.stream.Stream;

public interface FetchDatasetPort {

    boolean supports(String source);

    Stream<DataRecord> fetch(DatasetSpec dataset, Object key);
}
