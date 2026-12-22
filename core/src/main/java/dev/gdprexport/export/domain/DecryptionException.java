package dev.gdprexport.export.domain;

public class DecryptionException extends RuntimeException {

    public DecryptionException(String decryptor, String reason) {
        super("decryptor '" + decryptor + "' could not decrypt a value: " + reason);
    }

    public DecryptionException(String decryptor, String reason, Throwable cause) {
        super("decryptor '" + decryptor + "' could not decrypt a value: " + reason, cause);
    }
}
