package com.salon.ai.recommendation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * @param photoId one of the client's photos (JPEG, PNG or WebP)
 * @param brief   what the stylist and client want; must not contain names or contact details
 */
public record RecommendationRequest(@NotNull UUID photoId, @Size(max = 1000) String brief) {
}
