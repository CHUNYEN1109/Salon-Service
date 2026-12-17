package com.salon.media;

import java.time.Instant;
import java.util.UUID;

/** {@code url} is a short-lived presigned URL. */
public record PhotoResponse(UUID id, UUID visitId, PhotoKind kind, String contentType, String url, Instant takenAt) {
}
