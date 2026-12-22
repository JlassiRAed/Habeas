package dev.gdprexport.export.domain;

public class FetchException extends RuntimeException {

    public FetchException(String dataset, Throwable cause) {
        super("failed to fetch dataset '" + dataset + "'", cause);
    }

    public FetchException(String dataset, String reason) {
        super("failed to fetch dataset '" + dataset + "': " + reason);
    }
}
