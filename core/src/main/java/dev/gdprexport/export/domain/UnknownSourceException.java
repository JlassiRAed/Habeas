package dev.gdprexport.export.domain;

public class UnknownSourceException extends RuntimeException {

    public UnknownSourceException(String source) {
        super("no adapter supports source '" + source + "'");
    }
}
