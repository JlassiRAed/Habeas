package dev.gdprexport.export.domain;

public record Category(String name, String label, DatasetSpec root) {

    public Category {
        Require.text(name, "category name");
        Require.text(label, "category label");
    }
}
