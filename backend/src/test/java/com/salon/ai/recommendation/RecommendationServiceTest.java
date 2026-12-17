package com.salon.ai.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.salon.ai.recommendation.StyleAdvice.Style;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Validation of advisor output; the full flow is covered by {@code RecommendationFlowTest}. */
class RecommendationServiceTest {

    private static Style style(String name) {
        return new Style(name, " Desc ", "Why", MaintenanceLevel.LOW, "Prompt");
    }

    @Test
    void keepsAtMostFiveStylesAndTrims() {
        List<Style> many = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            many.add(style("Style " + i));
        }

        StyleAdvice valid = RecommendationService.validate(new StyleAdvice(many));

        assertThat(valid.styles()).hasSize(5);
        assertThat(valid.styles().getFirst().description()).isEqualTo("Desc");
    }

    @Test
    void rejectsEmptyOrIncompleteAdvice() {
        assertThatThrownBy(() -> RecommendationService.validate(new StyleAdvice(List.of())))
            .isInstanceOf(StyleAdvisorException.class);
        assertThatThrownBy(() -> RecommendationService.validate(new StyleAdvice(List.of(style(" ")))))
            .isInstanceOf(StyleAdvisorException.class);
        assertThatThrownBy(() -> RecommendationService.validate(
            new StyleAdvice(List.of(new Style("A", "B", "C", null, "D"))))).isInstanceOf(StyleAdvisorException.class);
    }
}
