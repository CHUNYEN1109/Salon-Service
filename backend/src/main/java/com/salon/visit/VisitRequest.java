package com.salon.visit;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Create or replace a visit. {@code stylistId} must be a member of the caller's salon (or null). */
public record VisitRequest(
    @NotNull Instant visitedAt,
    @NotBlank @Size(max = 200) String styleName,
    UUID stylistId,
    List<ServiceType> services,
    @Size(max = 2000) String colourFormula,
    @Size(max = 2000) String productsUsed,
    @Size(max = 4000) String notes,
    @Min(1) @Max(5) Integer clientRating) {
}
