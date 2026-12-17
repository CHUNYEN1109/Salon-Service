package com.salon.ai.imagegen;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stand-in until a real image-editing service is chosen: returns the client's photo with a tint and
 * a caption naming the style, so the whole flow (queue, storage, UI) can be built and tested.
 */
@Component
@ConditionalOnProperty(name = "ai.image-provider", havingValue = "fake", matchIfMissing = true)
class FakeImageGenerationProvider implements ImageGenerationProvider {

    private static final int MAX_EDGE = 1024;

    @Override
    public String name() {
        return "fake";
    }

    @Override
    public GeneratedPicture generate(byte[] sourcePhoto, String sourceContentType, String styleName, String prompt) {
        BufferedImage source = read(sourcePhoto);
        int w = source == null ? 768 : source.getWidth();
        int h = source == null ? 1024 : source.getHeight();
        double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(w, h));
        w = Math.max(1, (int) (w * scale));
        h = Math.max(1, (int) (h * scale));

        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0xEBCFCB));
        g.fillRect(0, 0, w, h);
        if (source != null) {
            g.drawImage(source, 0, 0, w, h, null);
        }
        // A tint derived from the style name, so each style's preview looks different.
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
        g.setColor(Color.getHSBColor((Math.abs(styleName.hashCode()) % 360) / 360f, 0.55f, 0.75f));
        g.fillRect(0, 0, w, h);
        g.setComposite(AlphaComposite.SrcOver);
        caption(g, w, h, styleName);
        g.dispose();

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(out, "png", bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new GeneratedPicture(bytes.toByteArray(), "image/png");
    }

    private static void caption(Graphics2D g, int w, int h, String styleName) {
        int band = Math.max(48, h / 9);
        g.setColor(new Color(58, 26, 36, 200));
        g.fillRect(0, h - band, w, band);
        try {
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(14, band / 3)));
            g.drawString(styleName + " (placeholder preview)", band / 3, h - band / 3);
        } catch (RuntimeException | Error e) {
            // Minimal JREs without fonts can't draw text; the tinted image is still a usable stand-in.
        }
    }

    private static BufferedImage read(byte[] bytes) {
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            return null;
        }
    }
}
