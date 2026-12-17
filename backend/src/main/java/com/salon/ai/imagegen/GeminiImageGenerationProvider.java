package com.salon.ai.imagegen;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.salon.ai.AiProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Set;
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
 * Makes previews with a Gemini image model: sends the client's photo and a hair-only instruction to
 * {@code generateContent} and returns the edited picture. Only the photo and the style's own text are
 * sent, never names or contact details.
 */
@Component
@ConditionalOnProperty(name = "ai.image-provider", havingValue = "gemini")
class GeminiImageGenerationProvider implements ImageGenerationProvider {

    private static final Logger log = LoggerFactory.getLogger(GeminiImageGenerationProvider.class);
    private static final String NOT_SET_UP =
        "Previews aren't set up correctly. Ask your administrator to check the image service key.";
    /** Quota used up, or none on the plan (the free tier allows no image requests): retrying cannot help. */
    private static final String NO_QUOTA =
        "The image service account has no quota left for previews. Ask your administrator to check its billing.";
    private static final Set<String> DECLINED = Set.of("SAFETY", "IMAGE_SAFETY", "PROHIBITED_CONTENT",
        "IMAGE_PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "RECITATION", "IMAGE_RECITATION");

    private final AiProperties.Gemini settings;
    private final RestClient http;

    GeminiImageGenerationProvider(AiProperties props) {
        this.settings = props.gemini();
        HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(settings.timeout());
        this.http = RestClient.builder().baseUrl(settings.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public String name() {
        return "gemini:" + settings.model();
    }

    @Override
    public GeneratedPicture generate(byte[] sourcePhoto, String sourceContentType, String styleName, String prompt) {
        if (settings.apiKey() == null || settings.apiKey().isBlank()) {
            throw new ImageGenerationException(NOT_SET_UP, false);
        }
        Request request = new Request(
            List.of(new Content(List.of(
                Part.text(PreviewPrompt.forStyle(styleName, prompt)),
                Part.image(sourceContentType, Base64.getEncoder().encodeToString(sourcePhoto))))),
            new GenerationConfig(List.of("TEXT", "IMAGE")));
        Response response;
        try {
            response = http.post()
                .uri("/v1/models/{model}:generateContent", settings.model())
                .header("x-goog-api-key", settings.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(Response.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Gemini image request failed with HTTP {}", status);
            if (status == 401 || status == 403) {
                throw new ImageGenerationException(NOT_SET_UP, false, e);
            }
            if (status == 429 && e.getResponseBodyAsString().toLowerCase(java.util.Locale.ROOT).contains("billing")) {
                throw new ImageGenerationException(NO_QUOTA, false, e);
            }
            if (status == 429) {
                throw new ImageGenerationException("The image service is busy right now.", true, e);
            }
            if (status >= 500) {
                throw new ImageGenerationException("The image service had a problem.", true, e);
            }
            throw new ImageGenerationException("The image service couldn't use this photo.", false, e);
        } catch (ResourceAccessException e) {
            throw new ImageGenerationException("The image service didn't answer in time.", true, e);
        }
        return picture(response);
    }

    private static GeneratedPicture picture(Response response) {
        if (response == null) {
            throw new ImageGenerationException("No preview came back.", true);
        }
        if (response.promptFeedback() != null && response.promptFeedback().blockReason() != null) {
            throw new ImageGenerationException("The image service declined to make a preview from this photo.", false);
        }
        List<Candidate> candidates = response.candidates() == null ? List.of() : response.candidates();
        for (Candidate candidate : candidates) {
            if (candidate.content() != null && candidate.content().parts() != null) {
                for (Part part : candidate.content().parts()) {
                    InlineData data = part.inlineData();
                    if (data != null && data.data() != null && data.mimeType() != null
                            && data.mimeType().startsWith("image/")) {
                        try {
                            return new GeneratedPicture(Base64.getDecoder().decode(data.data()), data.mimeType());
                        } catch (IllegalArgumentException e) {
                            throw new ImageGenerationException("The preview came back damaged.",
                                true, e);
                        }
                    }
                }
            }
        }
        boolean declined = candidates.stream().anyMatch(c -> c.finishReason() != null && DECLINED.contains(c.finishReason()));
        if (declined) {
            throw new ImageGenerationException("The image service declined to make this preview.", false);
        }
        throw new ImageGenerationException("No preview came back.", true);
    }

    record Request(List<Content> contents, GenerationConfig generationConfig) {
    }

    record GenerationConfig(List<String> responseModalities) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(List<Part> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Part(String text, InlineData inlineData) {

        static Part text(String text) {
            return new Part(text, null);
        }

        static Part image(String mimeType, String base64) {
            return new Part(null, new InlineData(mimeType, base64));
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record InlineData(String mimeType, String data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(List<Candidate> candidates, PromptFeedback promptFeedback) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PromptFeedback(String blockReason) {
    }
}
