package dev.gdprexport.export.domain;

import java.net.URI;
import java.time.Instant;

public record DownloadLink(URI url, Instant expiresAt) {
}
