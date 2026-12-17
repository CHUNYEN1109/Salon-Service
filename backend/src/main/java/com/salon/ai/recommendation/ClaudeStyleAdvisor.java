package com.salon.ai.recommendation;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaBase64ImageSource;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.salon.ai.AiProperties;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Style ideas from Claude: one request with the photo and an anonymous hair profile, answered as
 * JSON matching {@link StyleAdvice} (structured outputs), then validated. Server-side refusal
 * fallbacks are on, so a request a safety classifier declines can be answered by a fallback model.
 */
@Component
@ConditionalOnProperty(name = "ai.style-advisor", havingValue = "claude", matchIfMissing = true)
class ClaudeStyleAdvisor implements StyleAdvisor {

    static final String SYSTEM_PROMPT = """
        You are a senior hairstylist helping a salon colleague choose a new look for a client.
        You see one photo of the client and an anonymous summary of their hair and past salon visits.
        Suggest three distinct, realistic hairstyles that a salon could achieve from the client's
        current hair, best match first. Respect the stylist's brief. Judge face shape, hair density,
        texture and current colour from the photo. Keep colour advice in salon terms (levels, tones).
        Never guess or mention the client's identity, age, ethnicity or other personal attributes.""";

    private final AiProperties.Anthropic config;
    private volatile AnthropicClient client;

    ClaudeStyleAdvisor(AiProperties props) {
        this.config = props.anthropic();
    }

    @Override
    public String model() {
        return config.model();
    }

    @Override
    public StyleAdvice suggest(StyleBrief brief) {
        StructuredMessageCreateParams<StyleAdvice> params = MessageCreateParams.builder()
            .model(config.model())
            .maxTokens(16000L)
            .system(SYSTEM_PROMPT)
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()
            .addUserMessageOfContentBlockParams(List.of(
                BetaContentBlockParam.ofImage(BetaBase64ImageSource.builder()
                    .mediaType(BetaBase64ImageSource.MediaType.of(brief.photoContentType()))
                    .data(Base64.getEncoder().encodeToString(brief.photo()))
                    .build()),
                BetaContentBlockParam.ofText(describe(brief))))
            .outputConfig(StyleAdvice.class)
            .build();

        StructuredMessage<StyleAdvice> message;
        try {
            message = client().beta().messages().create(params);
        } catch (RateLimitException e) {
            throw new StyleAdvisorException("Claude is busy right now. Try again in a minute.", e);
        } catch (AnthropicServiceException e) {
            throw new StyleAdvisorException("Claude returned an error (HTTP " + e.statusCode() + "). Try again later.", e);
        } catch (AnthropicException e) {
            throw new StyleAdvisorException("Couldn't reach Claude. Try again later.", e);
        }

        BetaStopReason stop = message.stopReason().orElse(null);
        if (BetaStopReason.REFUSAL.equals(stop)) {
            throw new StyleAdvisorException("Claude declined to suggest styles for this photo. Try a different photo.");
        }
        if (BetaStopReason.MAX_TOKENS.equals(stop)) {
            throw new StyleAdvisorException("Claude's answer was cut off. Try again.");
        }
        try {
            return message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .findFirst()
                .orElseThrow(() -> new StyleAdvisorException("Claude didn't return any style ideas. Try again."));
        } catch (AnthropicException e) {
            throw new StyleAdvisorException("Claude's answer wasn't in the expected format. Try again.", e);
        }
    }

    /** The text part of the request. Deliberately has no access to names or contact details. */
    static String describe(StyleBrief brief) {
        StringBuilder text = new StringBuilder("Client hair profile (anonymous):\n");
        text.append("- Hair type: ").append(brief.hairType() == null ? "not recorded" : brief.hairType()).append('\n');
        if (brief.pastVisits().isEmpty()) {
            text.append("- No previous visits recorded.\n");
        } else {
            text.append("Recent salon visits, newest first:\n");
            for (PastVisit v : brief.pastVisits()) {
                text.append("- ").append(v.date()).append(": ").append(v.styleName());
                if (!v.services().isEmpty()) {
                    text.append(". Services: ").append(v.services().stream().collect(Collectors.joining(", ")));
                }
                if (v.colourFormula() != null) {
                    text.append(". Colour formula: ").append(v.colourFormula().replace('\n', ';'));
                }
                text.append('\n');
            }
        }
        text.append("Stylist's brief: ")
            .append(brief.stylistBrief() == null || brief.stylistBrief().isBlank() ? "none given" : brief.stylistBrief())
            .append("\n\nSuggest three hairstyles for this client.");
        return text.toString();
    }

    private AnthropicClient client() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    if (config.apiKey() == null || config.apiKey().isBlank()) {
                        throw new StyleAdvisorException("AI style ideas aren't set up: ANTHROPIC_API_KEY is missing.");
                    }
                    var builder = AnthropicOkHttpClient.builder()
                        .apiKey(config.apiKey())
                        .timeout(config.timeout())
                        .maxRetries(config.maxRetries());
                    if (config.baseUrl() != null && !config.baseUrl().isBlank()) {
                        builder.baseUrl(config.baseUrl());
                    }
                    client = builder.build();
                }
            }
        }
        return client;
    }
}
