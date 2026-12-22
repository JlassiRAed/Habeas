package dev.gdprexport.export.infra.in.config;

import java.util.List;
import java.util.Map;

final class YamlModel {

    private YamlModel() {
    }

    record Root(List<Source> sources, List<Decryptor> decryptors, List<Category> categories) {

        Root {
            sources = orEmpty(sources);
            decryptors = orEmpty(decryptors);
            categories = orEmpty(categories);
        }
    }

    record Source(String name, String type, Map<String, String> connection) {

        Source {
            connection = orEmpty(connection);
        }
    }

    record Decryptor(String name, String type, Map<String, String> settings) {

        Decryptor {
            settings = orEmpty(settings);
        }
    }

    record Category(String name, String label, Dataset dataset) {
    }

    record Dataset(String name, String source, String entity, String match, String parent,
                   List<String> exclude, Map<String, String> decrypt, Map<String, String> alias,
                   List<Dataset> children) {

        Dataset {
            exclude = orEmpty(exclude);
            decrypt = orEmpty(decrypt);
            alias = orEmpty(alias);
            children = orEmpty(children);
        }
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static <K, V> Map<K, V> orEmpty(Map<K, V> map) {
        return map == null ? Map.of() : map;
    }
}
