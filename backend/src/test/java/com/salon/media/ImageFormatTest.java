package com.salon.media;

import static org.assertj.core.api.Assertions.assertThat;

import com.salon.TestImages;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ImageFormatTest {

    @Test
    void detectsFormatsFromContent() {
        assertThat(ImageFormat.sniff(TestImages.png())).contains(ImageFormat.PNG);
        assertThat(ImageFormat.sniff(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).contains(ImageFormat.JPEG);
        assertThat(ImageFormat.sniff("RIFF0000WEBPVP8 ".getBytes(StandardCharsets.US_ASCII))).contains(ImageFormat.WEBP);
        assertThat(ImageFormat.sniff("\0\0\0\u0018ftypheic".getBytes(StandardCharsets.US_ASCII))).contains(ImageFormat.HEIC);
    }

    @Test
    void rejectsNonImages() {
        assertThat(ImageFormat.sniff("<html>".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(ImageFormat.sniff(new byte[0])).isEmpty();
    }
}
