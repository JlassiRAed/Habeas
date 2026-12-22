package dev.gdprexport.export.domain;

import java.io.IOException;
import java.io.InputStream;

@FunctionalInterface
public interface FileContent {

    InputStream open() throws IOException;
}
