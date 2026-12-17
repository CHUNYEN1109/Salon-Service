package com.salon.ai.recommendation;

import java.util.List;

/**
 * Suggests hairstyles from a photo and anonymous hair history. Implementations must never receive
 * client names or contact details: {@link StyleBrief} has no fields for them.
 */
public interface StyleAdvisor {

    StyleAdvice suggest(StyleBrief brief);

    /** Model id recorded on each recommendation, for audit. */
    String model();

    /**
     * Everything an advisor may see about the client.
     *
     * @param hairType     null if unknown
     * @param pastVisits   most recent first; style, services and colour formula only (no free-text notes)
     * @param stylistBrief what the stylist asks for; the UI tells staff not to include personal details
     */
    record StyleBrief(byte[] photo, String photoContentType, String hairType, List<PastVisit> pastVisits,
            String stylistBrief) {
    }

    record PastVisit(String date, String styleName, List<String> services, String colourFormula) {
    }
}
