package com.salon.visit;

import com.salon.media.PhotoResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** {@code stylistName} is null if no stylist was set or their account was deleted. */
public record VisitResponse(UUID id, UUID clientId, Instant visitedAt, String styleName, List<ServiceType> services,
        String colourFormula, String productsUsed, String notes, Integer clientRating, UUID stylistId,
        String stylistName, List<PhotoResponse> photos) {

    static VisitResponse of(Visit v, String stylistName, List<PhotoResponse> photos) {
        return new VisitResponse(v.getId(), v.getClientId(), v.getVisitedAt(), v.getStyleName(), v.getServices(),
            v.getColourFormula(), v.getProductsUsed(), v.getNotes(),
            v.getClientRating() == null ? null : v.getClientRating().intValue(), v.getStylistId(), stylistName,
            photos);
    }
}
