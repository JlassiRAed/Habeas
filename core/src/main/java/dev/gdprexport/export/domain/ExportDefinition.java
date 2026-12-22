package dev.gdprexport.export.domain;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record ExportDefinition(List<Category> categories) {

    public ExportDefinition {
        categories = List.copyOf(categories);
        if (categories.isEmpty()) {
            throw new IllegalArgumentException("an export needs at least one category");
        }
        if (categoryNames(categories).size() != categories.size()) {
            throw new IllegalArgumentException("category names must be unique");
        }
    }

    public Set<String> categoryNames() {
        return categoryNames(categories);
    }

    private static Set<String> categoryNames(List<Category> categories) {
        return categories.stream().map(Category::name).collect(Collectors.toUnmodifiableSet());
    }
}
