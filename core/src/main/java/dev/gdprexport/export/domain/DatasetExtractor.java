package dev.gdprexport.export.domain;

import dev.gdprexport.export.port.out.DecryptValuePort;
import dev.gdprexport.export.port.out.FetchDatasetPort;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toMap;

public class DatasetExtractor {

    private final List<FetchDatasetPort> fetchers;
    private final List<DecryptValuePort> decryptors;

    public DatasetExtractor(List<FetchDatasetPort> fetchers, List<DecryptValuePort> decryptors) {
        this.fetchers = List.copyOf(fetchers);
        this.decryptors = List.copyOf(decryptors);
    }

    public Stream<DataRecord> extract(DatasetSpec dataset, Object key) {
        return fetcherFor(dataset).fetch(dataset, key)
                .map(record -> decrypted(record, dataset))
                .map(parent -> withChildren(parent, dataset))
                .map(record -> record.present(dataset.excluded(), dataset.aliases()));
    }

    private DataRecord withChildren(DataRecord parent, DatasetSpec dataset) {
        return parent.withChildren(dataset.children().stream()
                .collect(toMap(DatasetSpec::name, child -> extract(child, parent.get(child.parentField())).toList())));
    }

    private DataRecord decrypted(DataRecord record, DatasetSpec dataset) {
        Map<String, Object> fields = new LinkedHashMap<>(record.fields());
        dataset.decrypted().forEach((field, decryptor) ->
                fields.computeIfPresent(field, (name, value) -> decryptorFor(decryptor).decrypt(value)));
        return new DataRecord(fields, record.children());
    }

    private DecryptValuePort decryptorFor(String name) {
        return decryptors.stream()
                .filter(decryptor -> decryptor.supports(name))
                .findFirst()
                .orElseThrow(() -> new UnknownDecryptorException(name));
    }

    private FetchDatasetPort fetcherFor(DatasetSpec dataset) {
        return fetchers.stream()
                .filter(fetcher -> fetcher.supports(dataset.source()))
                .findFirst()
                .orElseThrow(() -> new UnknownSourceException(dataset.source()));
    }
}
