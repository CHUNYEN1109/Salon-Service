package com.salon.ai.imagegen;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.salon.ai.AiProperties;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Makes previews with an image model on a local Ollama server (e.g. FLUX.2 Klein): sends the
 * client's photo and the hair-only instruction to {@code /api/generate}, which returns the edited
 * picture as base64. Free, and the photo never leaves the machine running Ollama.
 */
@Component
@ConditionalOnProperty(name = "ai.image-provider", havingValue = "ollama")
class OllamaImageGenerationProvider implements ImageGenerationProvider {

    private static final Logger log = LoggerFactory.getLogger(OllamaImageGenerationProvider.class);

    private final AiProperties.Ollama settings;
    private final RestClient http;

    OllamaImageGenerationProvider(AiProperties props) {
        this.settings = props.ollama();
        HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(settings.timeout());
        this.http = RestClient.builder().baseUrl(settings.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public String name() {
        return "ollama:" + settings.model();
    }

    @Override
    public GeneratedPicture generate(byte[] sourcePhoto, String sourceContentType, String styleName, String prompt) {
        int[] size = outputSize(sourcePhoto, settings.longEdge());
        Request request = new Request(settings.model(), PreviewPrompt.forStyle(styleName, prompt),
            List.of(Base64.getEncoder().encodeToString(sourcePhoto)), false, size[0], size[1], settings.steps());
        Response response;
        try {
            response = http.post()
                .uri("/api/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(Response.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Ollama image request failed with HTTP {}: {}", status, e.getResponseBodyAsString());
            if (status == 404) {
                throw new ImageGenerationException("The preview model isn't installed. Ask your administrator to run "
                    + "\"ollama pull " + settings.model() + "\".", false, e);
            }
            if (status == 400) {
                throw new ImageGenerationException("The preview model can't edit photos. Ask your administrator to "
                    + "check the Ollama image model.", false, e);
            }
            throw new ImageGenerationException("The preview model had a problem.", true, e);
        } catch (ResourceAccessException e) {
            String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
            throw new ImageGenerationException(message.contains("timed out") || message.contains("timeout")
                ? "The preview took too long to make."
                : "The preview service isn't running. Ask your administrator to start Ollama.", true, e);
        }
        if (response == null || response.image() == null || response.image().isBlank()) {
            throw new ImageGenerationException(response != null && response.error() != null
                ? "The preview model had a problem." : "No preview came back.", true);
        }
        try {
            return new GeneratedPicture(Base64.getDecoder().decode(response.image()), "image/png");
        } catch (IllegalArgumentException e) {
            throw new ImageGenerationException("The preview came back damaged.", true, e);
        }
    }

    /** Keeps the photo's shape, with the longer side at {@code longEdge}; both sides a multiple of 16. */
    static int[] outputSize(byte[] photo, int longEdge) {
        BufferedImage image = null;
        try {
            image = ImageIO.read(new ByteArrayInputStream(photo));
        } catch (IOException e) {
            // fall through to a square preview
        }
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
            return new int[] {roundTo16(longEdge), roundTo16(longEdge)};
        }
        double scale = (double) longEdge / Math.max(image.getWidth(), image.getHeight());
        return new int[] {roundTo16(image.getWidth() * scale), roundTo16(image.getHeight() * scale)};
    }

    private static int roundTo16(double pixels) {
        return Math.max(16, (int) Math.round(pixels / 16) * 16);
    }

    record Request(String model, String prompt, List<String> images, boolean stream, int width, int height, int steps) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(String image, String error) {
    }
}
