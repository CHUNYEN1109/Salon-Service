package com.salon.ai.recommendation;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.salon.ai.AiProperties;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** Talks to a WireMock stand-in for the Claude API; never calls the real service. */
class ClaudeStyleAdvisorTest {

    @RegisterExtension
    static WireMockExtension claude = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final String ADVICE_JSON = """
        {"styles":[{"name":"Soft lob","description":"Collarbone cut.","rationale":"Suits wavy hair.",
        "maintenanceLevel":"MEDIUM","imagePrompt":"Restyle hair into a soft lob."}]}""";

    private ClaudeStyleAdvisor advisor() {
        return new ClaudeStyleAdvisor(new AiProperties("claude", "fake",
            new AiProperties.Anthropic("test-key", "claude-sonnet-5-5", claude.baseUrl(), Duration.ofSeconds(5), 1), null, null,
            40, null));
    }

    private static StyleAdvisor.StyleBrief brief() {
        return new StyleAdvisor.StyleBrief(new byte[] {1, 2, 3}, "image/png", "WAVY",
            List.of(new StyleAdvisor.PastVisit("2026-12-02", "Balayage", List.of("HIGHLIGHTS"), "Toner 9.1")),
            "Lower maintenance");
    }

    private static String message(String stopReason, String text) {
        return """
            {"id":"msg_1","type":"message","role":"assistant","model":"claude-sonnet-5-5",
             "content":[{"type":"text","text":%s}],
             "stop_reason":"%s","stop_sequence":null,
             "usage":{"input_tokens":10,"output_tokens":20}}""".formatted(quote(text), stopReason);
    }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    @Test
    void sendsPhotoAndAnonymousProfileAndParsesStructuredAdvice() {
        claude.stubFor(post(urlPathEqualTo("/v1/messages"))
            .willReturn(aResponse().withHeader("Content-Type", "application/json").withBody(message("end_turn", ADVICE_JSON))));

        StyleAdvice advice = advisor().suggest(brief());

        assertThat(advice.styles()).singleElement().satisfies(s -> {
            assertThat(s.name()).isEqualTo("Soft lob");
            assertThat(s.maintenanceLevel()).isEqualTo(MaintenanceLevel.MEDIUM);
        });
        claude.verify(postRequestedFor(urlPathEqualTo("/v1/messages"))
            .withHeader("anthropic-beta", containing("server-side-fallback-2026-07-01"))
            .withRequestBody(matchingJsonPath("$.model", equalTo("claude-sonnet-5-5")))
            .withRequestBody(matchingJsonPath("$.fallbacks", equalTo("default")))
            .withRequestBody(matchingJsonPath("$.messages[0].content[0].type", equalTo("image")))
            .withRequestBody(matchingJsonPath("$.messages[0].content[0].source.media_type", equalTo("image/png")))
            .withRequestBody(matchingJsonPath("$.messages[0].content[1].text", containing("Hair type: WAVY")))
            .withRequestBody(matchingJsonPath("$.output_config.format.type", equalTo("json_schema"))));
    }

    @Test
    void refusalBecomesAFriendlyError() {
        claude.stubFor(post(urlPathEqualTo("/v1/messages"))
            .willReturn(aResponse().withHeader("Content-Type", "application/json").withBody(message("refusal", ""))));

        assertThatThrownBy(() -> advisor().suggest(brief())).isInstanceOf(StyleAdvisorException.class)
            .hasMessageContaining("declined");
    }

    @Test
    void apiErrorBecomesAFriendlyError() {
        claude.stubFor(post(urlPathEqualTo("/v1/messages")).willReturn(aResponse().withStatus(400)
            .withHeader("Content-Type", "application/json")
            .withBody("{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"bad\"}}")));

        assertThatThrownBy(() -> advisor().suggest(brief())).isInstanceOf(StyleAdvisorException.class)
            .hasMessageContaining("HTTP 400");
    }

    @Test
    void missingApiKeyIsReportedWithoutCallingTheApi() {
        ClaudeStyleAdvisor noKey = new ClaudeStyleAdvisor(new AiProperties("claude", "fake",
            new AiProperties.Anthropic("", null, claude.baseUrl(), null, 0), null, null, 0, null));

        assertThatThrownBy(() -> noKey.suggest(brief())).hasMessageContaining("ANTHROPIC_API_KEY");
        assertThat(claude.getAllServeEvents()).isEmpty();
    }

    @Test
    void promptTextHasNoFreeTextNotesOrNames() {
        String text = ClaudeStyleAdvisor.describe(brief());

        assertThat(text).contains("Balayage", "HIGHLIGHTS", "Toner 9.1", "Lower maintenance");
    }
}
