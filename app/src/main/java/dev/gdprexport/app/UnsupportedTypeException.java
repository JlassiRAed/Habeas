package dev.gdprexport.app;

import java.util.Collection;
import java.util.TreeSet;

public class UnsupportedTypeException extends RuntimeException {

    public UnsupportedTypeException(String kind, String name, String type, Collection<String> supported) {
        super(kind + " '" + name + "' has unsupported type '" + type + "'; supported types: " + new TreeSet<>(supported));
    }
}
