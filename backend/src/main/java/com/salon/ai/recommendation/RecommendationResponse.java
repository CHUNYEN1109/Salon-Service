package com.salon.ai.recommendation;

import com.salon.ai.imagegen.PreviewImageService.Preview;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Poll until {@code status} is not PENDING; then poll each style's {@code preview} until it settles. */
public record RecommendationResponse(UUID id, UUID clientId, UUID sourcePhotoId, String sourcePhotoUrl, String brief,
        String model, RecommendationStatus status, String errorMessage, Instant createdAt, Instant completedAt,
        List<StyleResponse> styles) {

    /** {@code preview} is null until a preview has been queued. */
    public record StyleResponse(UUID id, int position, String name, String description, String rationale,
            MaintenanceLevel maintenanceLevel, boolean chosen, Preview preview) {
    }
}
