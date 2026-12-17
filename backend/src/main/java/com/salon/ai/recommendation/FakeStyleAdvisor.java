package com.salon.ai.recommendation;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Canned ideas for working offline ({@code ai.style-advisor=fake}). Never used in production. */
@Component
@ConditionalOnProperty(name = "ai.style-advisor", havingValue = "fake")
class FakeStyleAdvisor implements StyleAdvisor {

    @Override
    public String model() {
        return "fake-style-advisor";
    }

    @Override
    public StyleAdvice suggest(StyleBrief brief) {
        return new StyleAdvice(List.of(
            new StyleAdvice.Style("Soft layered lob",
                "Collarbone-length cut with long, soft layers and a gentle curtain fringe.",
                "Placeholder idea from the offline advisor; switch ai.style-advisor to claude for real ideas.",
                MaintenanceLevel.MEDIUM,
                "Restyle the hair into a collarbone-length layered lob with a soft curtain fringe."),
            new StyleAdvice.Style("Lived-in brunette",
                "Root drop to a soft natural shade, lengths glossed a tone lighter.",
                "Placeholder idea from the offline advisor.",
                MaintenanceLevel.LOW,
                "Recolour the hair to a lived-in soft brunette with a slightly darker root."),
            new StyleAdvice.Style("Textured pixie",
                "Short tapered pixie with piecey texture on top.",
                "Placeholder idea from the offline advisor.",
                MaintenanceLevel.HIGH,
                "Restyle the hair into a short textured pixie cut.")));
    }
}
