package com.salon.ai.recommendation;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;

/**
 * What a {@link StyleAdvisor} returns. Also the structured-output schema sent to Claude, so the
 * descriptions below are instructions to the model.
 */
public record StyleAdvice(
    @JsonPropertyDescription("Exactly three hairstyle suggestions, best match first")
    List<Style> styles) {

    public record Style(
        @JsonPropertyDescription("Short salon name for the style, e.g. 'Lived-in mushroom brown'. At most 80 characters.")
        String name,
        @JsonPropertyDescription("What the style is: cut, length, colour and finish, in two or three sentences for a stylist.")
        String description,
        @JsonPropertyDescription("Why it suits this client, based on the photo, hair type, history and brief. Two or three sentences.")
        String rationale,
        @JsonPropertyDescription("How much upkeep the style needs between salon visits")
        MaintenanceLevel maintenanceLevel,
        @JsonPropertyDescription("Instruction for an image-editing model to restyle the hair in the client's photo into this style, "
            + "keeping the face, skin, expression, clothing and background unchanged. Describe only hair. No names.")
        String imagePrompt) {
    }
}
