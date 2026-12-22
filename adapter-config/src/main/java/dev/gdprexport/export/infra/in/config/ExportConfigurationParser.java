package dev.gdprexport.export.infra.in.config;

import dev.gdprexport.export.domain.Category;
import dev.gdprexport.export.domain.DatasetSpec;
import dev.gdprexport.export.domain.ExportDefinition;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toSet;

public class ExportConfigurationParser {

    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([A-Za-z_][A-Za-z0-9_]*)}");
    private static final YAMLMapper YAML = YAMLMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final Function<String, String> variables;

    public ExportConfigurationParser(Function<String, String> variables) {
        this.variables = variables;
    }

    public ExportConfiguration parse(Path file) {
        try {
            return parse(Files.readString(file));
        } catch (IOException failure) {
            throw new InvalidExportConfigurationException("cannot read configuration file " + file.getFileName());
        }
    }

    public ExportConfiguration parse(String yaml) {
        YamlModel.Root root;
        try {
            root = YAML.readValue(yaml, YamlModel.Root.class);
        } catch (JacksonException failure) {
            throw new InvalidExportConfigurationException("invalid configuration: " + failure.getOriginalMessage());
        }
        List<SourceSettings> sources = sourcesOf(root);
        List<DecryptorSettings> decryptors = decryptorsOf(root);
        ExportDefinition definition = described("export", () -> new ExportDefinition(root.categories().stream()
                .map(category -> described("category '" + category.name() + "'", () -> categoryOf(category)))
                .toList()));
        requireDeclared(sources, definition);
        requireDeclaredDecryptors(decryptors, definition);
        return new ExportConfiguration(sources, decryptors, definition);
    }

    private List<SourceSettings> sourcesOf(YamlModel.Root root) {
        List<SourceSettings> sources = root.sources().stream()
                .map(source -> described("source '" + source.name() + "'", () -> sourceOf(source)))
                .toList();
        if (sources.stream().map(SourceSettings::name).distinct().count() != sources.size()) {
            throw new InvalidExportConfigurationException("source names must be unique");
        }
        return sources;
    }

    private List<DecryptorSettings> decryptorsOf(YamlModel.Root root) {
        List<DecryptorSettings> decryptors = root.decryptors().stream()
                .map(decryptor -> described("decryptor '" + decryptor.name() + "'", () -> decryptorOf(decryptor)))
                .toList();
        if (decryptors.stream().map(DecryptorSettings::name).distinct().count() != decryptors.size()) {
            throw new InvalidExportConfigurationException("decryptor names must be unique");
        }
        return decryptors;
    }

    private DecryptorSettings decryptorOf(YamlModel.Decryptor decryptor) {
        return new DecryptorSettings(decryptor.name(), decryptor.type(), resolve(decryptor.settings(), "setting"));
    }

    private SourceSettings sourceOf(YamlModel.Source source) {
        return new SourceSettings(source.name(), source.type(), resolve(source.connection(), "connection setting"));
    }

    private Map<String, String> resolve(Map<String, String> settings, String label) {
        Map<String, String> resolved = new LinkedHashMap<>();
        settings.forEach((key, value) -> resolved.put(key, resolve(value, label + " '" + key + "'")));
        return resolved;
    }

    private String resolve(String value, String description) {
        if (value == null) {
            throw new IllegalArgumentException(description + " has no value");
        }
        return VARIABLE.matcher(value).replaceAll((MatchResult variable) -> {
            String resolved = variables.apply(variable.group(1));
            if (resolved == null) {
                throw new IllegalArgumentException("environment variable '" + variable.group(1)
                        + "' is not set (used by " + description + ")");
            }
            return Matcher.quoteReplacement(resolved);
        });
    }

    private static Category categoryOf(YamlModel.Category category) {
        if (category.dataset() == null) {
            throw new IllegalArgumentException("a category needs a dataset");
        }
        return new Category(category.name(), category.label(), datasetOf(category.dataset(), category.name(), null));
    }

    private static DatasetSpec datasetOf(YamlModel.Dataset dataset, String name, String inheritedSource) {
        String source = dataset.source() != null ? dataset.source() : inheritedSource;
        DatasetSpec.Builder builder = DatasetSpec.named(name)
                .source(source)
                .entity(dataset.entity())
                .matchField(dataset.match())
                .parentField(dataset.parent())
                .exclude(dataset.exclude().toArray(String[]::new));
        dataset.decrypt().forEach(builder::decrypt);
        dataset.alias().forEach(builder::alias);
        dataset.children().forEach(child -> builder.child(datasetOf(child, child.name(), source)));
        return builder.build();
    }

    private static void requireDeclared(List<SourceSettings> sources, ExportDefinition definition) {
        Set<String> declared = sources.stream().map(SourceSettings::name).collect(toSet());
        String unknown = definition.categories().stream()
                .flatMap(category -> flatten(category.root()))
                .map(DatasetSpec::source)
                .filter(source -> !declared.contains(source))
                .distinct()
                .collect(joining(", "));
        if (!unknown.isEmpty()) {
            throw new InvalidExportConfigurationException("unknown source(s): " + unknown + "; declared sources: "
                    + declared.stream().sorted().collect(joining(", ")));
        }
    }

    private static void requireDeclaredDecryptors(List<DecryptorSettings> decryptors, ExportDefinition definition) {
        Set<String> declared = decryptors.stream().map(DecryptorSettings::name).collect(toSet());
        String unknown = definition.categories().stream()
                .flatMap(category -> flatten(category.root()))
                .flatMap(dataset -> dataset.decrypted().values().stream())
                .filter(decryptor -> !declared.contains(decryptor))
                .distinct()
                .collect(joining(", "));
        if (!unknown.isEmpty()) {
            throw new InvalidExportConfigurationException("unknown decryptor(s): " + unknown + "; declared decryptors: "
                    + declared.stream().sorted().collect(joining(", ")));
        }
    }

    private static Stream<DatasetSpec> flatten(DatasetSpec dataset) {
        return Stream.concat(Stream.of(dataset), dataset.children().stream().flatMap(ExportConfigurationParser::flatten));
    }

    private static <T> T described(String what, Supplier<T> build) {
        try {
            return build.get();
        } catch (IllegalArgumentException failure) {
            throw new InvalidExportConfigurationException(what + ": " + failure.getMessage());
        }
    }
}
