package com.salon.common;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/**
 * Opaque keyset cursor: the sort key and id of the last row of a page, base64url-encoded.
 * A cursor that cannot be decoded is a 400, never a silent restart from the first page.
 */
public record Cursor(String sortKey, UUID id) {

    private static final String SEPARATOR = "\n";

    public String encode() {
        String raw = sortKey + SEPARATOR + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** {@code null} or blank means "first page". */
    public static Cursor decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            int split = raw.lastIndexOf(SEPARATOR);
            return new Cursor(raw.substring(0, split), UUID.fromString(raw.substring(split + 1)));
        } catch (IllegalArgumentException | StringIndexOutOfBoundsException e) {
            throw new BadRequestException("Invalid cursor");
        }
    }
}
