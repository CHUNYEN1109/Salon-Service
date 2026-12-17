package com.salon.media;

import java.util.Optional;

/** Detects the real type of an uploaded image from its first bytes; the browser's claim is not trusted. */
enum ImageFormat {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp"),
    HEIC("image/heic");

    final String contentType;

    ImageFormat(String contentType) {
        this.contentType = contentType;
    }

    static Optional<ImageFormat> sniff(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return Optional.of(JPEG);
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return Optional.of(PNG);
        }
        if (b.length >= 12 && ascii(b, 0, "RIFF") && ascii(b, 8, "WEBP")) {
            return Optional.of(WEBP);
        }
        if (b.length >= 12 && ascii(b, 4, "ftyp")
                && (ascii(b, 8, "heic") || ascii(b, 8, "heix") || ascii(b, 8, "mif1") || ascii(b, 8, "msf1"))) {
            return Optional.of(HEIC);
        }
        return Optional.empty();
    }

    private static boolean ascii(byte[] b, int offset, String s) {
        for (int i = 0; i < s.length(); i++) {
            if (b[offset + i] != s.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
