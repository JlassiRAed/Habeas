package dev.gdprexport.export.domain;

public record SubjectId(String value) {

    public SubjectId {
        Require.text(value, "subject id");
    }
}
