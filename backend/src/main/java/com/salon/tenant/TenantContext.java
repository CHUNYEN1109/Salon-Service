package com.salon.tenant;

import java.util.Objects;
import java.util.UUID;

/** Who is acting and for which salon. Resolved from the database, never from request input. */
public record TenantContext(UUID salonId, UUID staffId, StaffRole role) {

    public TenantContext {
        Objects.requireNonNull(salonId, "salonId");
        Objects.requireNonNull(staffId, "staffId");
        Objects.requireNonNull(role, "role");
    }
}
