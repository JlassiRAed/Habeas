package dev.gdprexport.export.infra.in.rest;

import java.time.Instant;

public record DownloadLinkView(String url, Instant expiresAt) {
}
