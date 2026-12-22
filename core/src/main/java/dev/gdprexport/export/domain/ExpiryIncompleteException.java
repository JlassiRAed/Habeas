package dev.gdprexport.export.domain;

public class ExpiryIncompleteException extends RuntimeException {

    public ExpiryIncompleteException(int failed) {
        super(failed + " archive(s) could not be deleted and will be retried at the next run");
    }
}
