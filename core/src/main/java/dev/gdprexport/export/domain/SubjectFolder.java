package dev.gdprexport.export.domain;

public final class SubjectFolder {

    private static final String SEPARATOR = "/";

    private SubjectFolder() {
    }

    public static String of(DatasetSpec dataset, Object key) {
        String placeholder = "{" + dataset.matchField() + "}";
        if (!dataset.entity().contains(placeholder)) {
            throw new FetchException(dataset.name(), "the entity must contain the placeholder " + placeholder);
        }
        String subject = String.valueOf(key);
        if (subject.isBlank() || subject.contains("/") || subject.contains("\\") || subject.contains("..")) {
            throw new FetchException(dataset.name(), "the subject id cannot be used in a storage path");
        }
        String folder = dataset.entity().replace(placeholder, subject);
        return folder.endsWith(SEPARATOR) ? folder : folder + SEPARATOR;
    }
}
