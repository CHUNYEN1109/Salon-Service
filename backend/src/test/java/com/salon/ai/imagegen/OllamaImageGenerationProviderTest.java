package com.salon.ai.imagegen;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.salon.TestImages;
import com.salon.ai.AiProperties;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** Talks to a WireMock stand-in for Ollama; never runs a real model. */
class OllamaImageGenerationProviderTest {

    @RegisterExtension
    static WireMockExtension ollama = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final byte[] EDITED = {9, 8, 7, 6};

    private OllamaImageGenerationProvider provider(String baseUrl) {
        return new OllamaImageGenerationProvider(new AiProperties("fake", "ollama", null, null,
            new AiProperties.Ollama(baseUrl, null, Duration.ofSeconds(5), 0, 0), 40, null));
    }

    private ImageGenerationProvider.GeneratedPicture generate(OllamaImageGenerationProvider p, byte[] photo) {
        return p.generate(photo, "image/png", "Soft lob", "Restyle the hair into a collarbone-length lob.");
    }

    private static void reply(int status, String body) {
        ollama.stubFor(post(urlPathEqualTo("/api/generate"))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body)));
    }

    @Test
    void sendsPhotoAndHairOnlyInstructionAndReturnsTheEditedPicture() throws IOException {
        reply(200, """
            {"model":"x/flux2-klein","created_at":"2026-12-17T18:04:21Z","response":"","done":true,
             "done_reason":"stop","total_duration":36767183791,"image":"%s"}"""
            .formatted(Base64.getEncoder().encodeToString(EDITED)));
        byte[] portrait = png(600, 800);

        var picture = generate(provider(ollama.baseUrl()), portrait);

        assertThat(picture.bytes()).containsExactly(EDITED);
        assertThat(picture.contentType()).isEqualTo("image/png");
        ollama.verify(postRequestedFor(urlPathEqualTo("/api/generate"))
            .withRequestBody(matchingJsonPath("$.model", equalTo("x/flux2-klein")))
            .withRequestBody(matchingJsonPath("$.prompt", containing("new hairstyle: Soft lob")))
            .withRequestBody(matchingJsonPath("$.prompt", containing("Change only the hair")))
            .withRequestBody(matchingJsonPath("$.images[0]", equalTo(Base64.getEncoder().encodeToString(portrait))))
            .withRequestBody(matchingJsonPath("$.stream", equalTo("false")))
            // 600x800 photo, longer side 512: keeps the 3:4 shape in multiples of 16
            .withRequestBody(matchingJsonPath("$.width", equalTo("384")))
            .withRequestBody(matchingJsonPath("$.height", equalTo("512")))
            .withRequestBody(matchingJsonPath("$.steps", equalTo("4"))));
    }

    @Test
    void missingModelFailsWithoutRetrying() {
        reply(404, """
            {"error":"model 'x/flux2-klein' not found"}""");

        var e = catchThrowableOfType(ImageGenerationException.class,
            () -> generate(provider(ollama.baseUrl()), TestImages.png()));

        assertThat(e.isRetryable()).isFalse();
        assertThat(e.getMessage()).contains("ollama pull x/flux2-klein");
    }

    @Test
    void modelCrashIsRetried() {
        reply(500, """
            {"error":"mlx runner failed: GPU Timeout Error"}""");

        var e = catchThrowableOfType(ImageGenerationException.class,
            () -> generate(provider(ollama.baseUrl()), TestImages.png()));

        assertThat(e.isRetryable()).isTrue();
    }

    @Test
    void ollamaNotRunningIsRetried() {
        var e = catchThrowableOfType(ImageGenerationException.class,
            () -> generate(provider("http://localhost:1"), TestImages.png()));

        assertThat(e.isRetryable()).isTrue();
        assertThat(e.getMessage()).contains("start Ollama");
    }

    @Test
    void unreadablePhotoGetsASquarePreview() {
        assertThat(OllamaImageGenerationProvider.outputSize(new byte[] {1, 2}, 500)).containsExactly(496, 496);
    }

    private static byte[] png(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }
}
