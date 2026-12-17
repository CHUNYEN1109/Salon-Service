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
import com.salon.ai.AiProperties;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** Talks to a WireMock stand-in for the Gemini API; never calls the real service. */
class GeminiImageGenerationProviderTest {

    @RegisterExtension
    static WireMockExtension gemini = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final String PATH = "/v1/models/gemini-nano-banana-2.1:generateContent";
    private static final byte[] PHOTO = {1, 2, 3};
    private static final byte[] EDITED = {9, 8, 7, 6};

    private GeminiImageGenerationProvider provider(String key) {
        return new GeminiImageGenerationProvider(new AiProperties("fake", "gemini", null,
            new AiProperties.Gemini(key, null, gemini.baseUrl(), Duration.ofSeconds(5)), null, 40, null));
    }

    private static ImageGenerationProvider.GeneratedPicture generate(GeminiImageGenerationProvider p) {
        return p.generate(PHOTO, "image/png", "Soft lob", "Restyle the hair into a collarbone-length lob.");
    }

    private static void reply(int status, String body) {
        gemini.stubFor(post(urlPathEqualTo(PATH))
            .willReturn(aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(body)));
    }

    @Test
    void sendsPhotoAndHairOnlyInstructionAndReturnsTheEditedPicture() {
        reply(200, """
            {"candidates":[{"content":{"role":"model","parts":[
              {"text":"Here is the new look."},
              {"inlineData":{"mimeType":"image/jpeg","data":"%s"}}]},"finishReason":"STOP"}],
             "usageMetadata":{"totalTokenCount":1290}}""".formatted(Base64.getEncoder().encodeToString(EDITED)));

        var picture = generate(provider("test-key"));

        assertThat(picture.bytes()).containsExactly(EDITED);
        assertThat(picture.contentType()).isEqualTo("image/jpeg");
        gemini.verify(postRequestedFor(urlPathEqualTo(PATH))
            .withHeader("x-goog-api-key", equalTo("test-key"))
            .withRequestBody(matchingJsonPath("$.contents[0].parts[0].text", containing("new hairstyle: Soft lob")))
            .withRequestBody(matchingJsonPath("$.contents[0].parts[0].text", containing("Change only the hair")))
            .withRequestBody(matchingJsonPath("$.contents[0].parts[0].text", containing("collarbone-length lob")))
            .withRequestBody(matchingJsonPath("$.contents[0].parts[1].inlineData.mimeType", equalTo("image/png")))
            .withRequestBody(matchingJsonPath("$.contents[0].parts[1].inlineData.data",
                equalTo(Base64.getEncoder().encodeToString(PHOTO))))
            .withRequestBody(matchingJsonPath("$.generationConfig.responseModalities[1]", equalTo("IMAGE"))));
        assertThat(provider("k").name()).isEqualTo("gemini:gemini-nano-banana-2.1");
    }

    @Test
    void blockedPhotoFailsWithoutRetrying() {
        reply(200, """
            {"promptFeedback":{"blockReason":"SAFETY"}}""");

        var e = catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("test-key")));

        assertThat(e.isRetryable()).isFalse();
        assertThat(e.getMessage()).contains("declined");
    }

    @Test
    void declinedImageFailsWithoutRetrying() {
        reply(200, """
            {"candidates":[{"content":{"parts":[{"text":"I can't help with that."}]},"finishReason":"IMAGE_SAFETY"}]}""");

        var e = catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("test-key")));

        assertThat(e.isRetryable()).isFalse();
    }

    @Test
    void textOnlyAnswerIsRetried() {
        reply(200, """
            {"candidates":[{"content":{"parts":[{"text":"Sure!"}]},"finishReason":"STOP"}]}""");

        var e = catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("test-key")));

        assertThat(e.isRetryable()).isTrue();
    }

    @Test
    void busyServiceIsRetriedAndBadKeyIsNot() {
        reply(429, """
            {"error":{"code":429,"status":"RESOURCE_EXHAUSTED"}}""");
        assertThat(catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("test-key")))
            .isRetryable()).isTrue();

        gemini.resetAll();
        reply(403, """
            {"error":{"code":403,"status":"PERMISSION_DENIED"}}""");
        var badKey = catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("wrong")));
        assertThat(badKey.isRetryable()).isFalse();
        assertThat(badKey.getMessage()).contains("image service key");
    }

    @Test
    void noQuotaOnThePlanIsNotRetried() {
        reply(429, """
            {"error":{"code":429,"status":"RESOURCE_EXHAUSTED","message":"You exceeded your current quota, please check your plan and billing details."}}""");

        var e = catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("test-key")));

        assertThat(e.isRetryable()).isFalse();
        assertThat(e.getMessage()).contains("billing");
    }

    @Test
    void missingKeyFailsWithoutCallingTheService() {
        var e = catchThrowableOfType(ImageGenerationException.class, () -> generate(provider("")));

        assertThat(e.isRetryable()).isFalse();
        assertThat(gemini.getAllServeEvents()).isEmpty();
    }
}
