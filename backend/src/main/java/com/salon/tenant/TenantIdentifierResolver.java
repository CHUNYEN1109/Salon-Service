package com.salon.tenant;

import java.util.UUID;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;

/**
 * Tells Hibernate which salon a new session belongs to. Every entity with a {@code @TenantId}
 * attribute is then filtered by {@code salon_id} on reads (including find-by-id) and stamped with it
 * on insert, so repositories cannot forget the tenant restriction.
 *
 * <p>Fails closed: with no tenant bound, sessions use {@link #NO_TENANT}, which matches no rows.
 * Registered by class name via {@code hibernate.tenant_identifier_resolver} so it also applies in
 * test slices that do not component-scan.
 */
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    /** Tenant id used when no salon is bound; no salon has this id. */
    public static final UUID NO_TENANT = new UUID(0L, 0L);

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return TenantScope.current().map(TenantContext::salonId).orElse(NO_TENANT);
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }
}
