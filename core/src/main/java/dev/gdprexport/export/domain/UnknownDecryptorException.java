package dev.gdprexport.export.domain;

public class UnknownDecryptorException extends RuntimeException {

    public UnknownDecryptorException(String decryptor) {
        super("no decryptor named '" + decryptor + "' is configured");
    }
}
