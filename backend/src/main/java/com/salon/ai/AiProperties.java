package com.salon.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param styleAdvisor   which {@code StyleAdvisor} makes style ideas: {@code claude} or {@code fake} (offline dev)
 * @param imageProvider  which {@code ImageGenerationProvider} makes previews: {@code ollama}, {@code gemini} or
 *                       {@code fake} (offline dev)
 * @param anthropic      Claude settings; the API key comes from the ANTHROPIC_API_KEY environment variable
 * @param gemini         Gemini image settings; the API key comes from the GEMINI_API_KEY environment variable
 * @param ollama         a local Ollama server with an image-editing model
 * @param monthlyIdeaLimit how many style-idea requests each salon may make per calendar month (UTC)
 * @param imageJobs      the preview-image worker
 */
@ConfigurationProperties("ai")
public record AiProperties(String styleAdvisor, String imageProvider, Anthropic anthropic, Gemini gemini,
        Ollama ollama, int monthlyIdeaLimit, ImageJobs imageJobs) {

    public AiProperties {
        if (styleAdvisor == null || styleAdvisor.isBlank()) {
            styleAdvisor = "claude";
        }
        if (imageProvider == null || imageProvider.isBlank()) {
            imageProvider = "fake";
        }
        if (anthropic == null) {
            anthropic = new Anthropic(null, null, null, null, 0);
        }
        if (gemini == null) {
            gemini = new Gemini(null, null, null, null);
        }
        if (ollama == null) {
            ollama = new Ollama(null, null, null, 0, 0);
        }
        if (monthlyIdeaLimit <= 0) {
            monthlyIdeaLimit = 40;
        }
        if (imageJobs == null) {
            imageJobs = new ImageJobs(true, null, 0);
        }
    }

    /**
     * @param baseUrl only overridden in tests (WireMock)
     */
    public record Anthropic(String apiKey, String model, String baseUrl, Duration timeout, int maxRetries) {

        public Anthropic {
            if (model == null || model.isBlank()) {
                model = "claude-sonnet-5-5";
            }
            if (timeout == null) {
                timeout = Duration.ofSeconds(120);
            }
            if (maxRetries <= 0) {
                maxRetries = 2;
            }
        }
    }

    /**
     * @param model   a Gemini model that edits images
     * @param baseUrl only overridden in tests (WireMock)
     */
    public record Gemini(String apiKey, String model, String baseUrl, Duration timeout) {

        public Gemini {
            if (model == null || model.isBlank()) {
                model = "gemini-nano-banana-2.1";
            }
            if (baseUrl == null || baseUrl.isBlank()) {
                baseUrl = "https://generativelanguage.googleapis.com";
            }
            if (timeout == null) {
                timeout = Duration.ofSeconds(120);
            }
        }
    }

    /**
     * @param model    an Ollama image model that accepts an input photo, e.g. {@code x/flux2-klein}
     * @param timeout  local generation is slow (about a minute per preview on an M2 Mac)
     * @param longEdge size of the preview's longer side in pixels; larger is slower and needs more memory
     * @param steps    diffusion steps; more is slower and usually sharper
     */
    public record Ollama(String baseUrl, String model, Duration timeout, int longEdge, int steps) {

        public Ollama {
            if (baseUrl == null || baseUrl.isBlank()) {
                baseUrl = "http://localhost:11434";
            }
            if (model == null || model.isBlank()) {
                model = "x/flux2-klein";
            }
            if (timeout == null) {
                timeout = Duration.ofMinutes(10);
            }
            if (longEdge <= 0) {
                longEdge = 512;
            }
            if (steps <= 0) {
                steps = 4;
            }
        }
    }

    /**
     * @param enabled      poll the queue (off in tests, which drive the worker directly)
     * @param pollInterval how often to look for queued jobs
     * @param maxAttempts  attempts before a job is marked FAILED
     */
    public record ImageJobs(boolean enabled, Duration pollInterval, int maxAttempts) {

        public ImageJobs {
            if (pollInterval == null) {
                pollInterval = Duration.ofSeconds(2);
            }
            if (maxAttempts <= 0) {
                maxAttempts = 3;
            }
        }
    }
}
