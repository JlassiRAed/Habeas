package dev.gdprexport.export.infra.out.archive;

import java.text.Normalizer;
import java.util.Locale;

final class Slug {

    private static final String FALLBACK = "data";

    private Slug() {
    }

    static String of(String label) {
        String slug = Normalizer.normalize(label, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return slug.isEmpty() ? FALLBACK : slug;
    }
}
