package com.salon.ai;

import com.salon.ai.recommendation.StyleAdvisorException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Prepares a client photo for an AI request (style ideas and previews): a supported type, and small
 * enough for the APIs' image limits.
 */
public final class AiImage {

    public static final Set<String> SUPPORTED = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");
    /** Raw size that stays under the 5 MB per-image API limit once base64-encoded. */
    private static final int MAX_RAW_BYTES = 3_700_000;
    private static final int MAX_EDGE = 1568;

    private AiImage() {
    }

    public record Prepared(byte[] bytes, String contentType) {
    }

    public static Prepared prepare(byte[] bytes, String contentType) {
        if (!SUPPORTED.contains(contentType)) {
            throw new StyleAdvisorException("Use a JPEG, PNG or WebP photo for style ideas.");
        }
        if (bytes.length <= MAX_RAW_BYTES) {
            return new Prepared(bytes, contentType);
        }
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
            if (source == null) {
                throw new StyleAdvisorException("This photo is too large for style ideas. Upload a smaller JPEG or PNG.");
            }
            double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(source.getWidth(), source.getHeight()));
            int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
            BufferedImage scaled = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(source, 0, 0, w, h, null);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(scaled, "jpg", out);
            return new Prepared(out.toByteArray(), "image/jpeg");
        } catch (IOException e) {
            throw new StyleAdvisorException("Couldn't read this photo. Try another one.", e);
        }
    }
}
