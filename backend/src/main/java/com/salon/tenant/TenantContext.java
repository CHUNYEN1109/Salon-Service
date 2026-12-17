package com.salon.tenant;

import java.util.Objects;
import java.util.UUID;

/** Who is acting and for which salon. Resolved from the database, never from request input. */
public record TenantContext(UUID salonId, UUID staffId, StaffRole role) {

    /** Staff id used by background jobs that act for a salon without a person behind them. */
    public static final UUID BACKGROUND_STAFF_ID = new UUID(0L, 0L);

    /**
     * For background work (e.g. the image-generation worker) that must read and write one salon's
     * data. Never bind this for an HTTP request. The role is the least privileged one that may use AI.
     */
    public static TenantContext forBackgroundWork(UUID salonId) {
        return new TenantContext(salonId, BACKGROUND_STAFF_ID, StaffRole.STYLIST);
    }

    public TenantContext {
        Objects.requireNonNull(salonId, "salonId");
        Objects.requireNonNull(staffId, "staffId");
        Objects.requireNonNull(role, "role");
    }
}
