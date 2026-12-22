package dev.gdprexport.export.port.out;

public interface DecryptValuePort {

    boolean supports(String decryptor);

    Object decrypt(Object value);
}
