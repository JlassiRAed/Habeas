package dev.gdprexport.export.domain;

public record RetryPolicy(int maxAttempts) {

    public RetryPolicy {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
    }

    public boolean isExhaustedBy(ExportState state) {
        return state.hasExhaustedRetries(maxAttempts);
    }
}
