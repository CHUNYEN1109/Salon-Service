package com.salon.tenant;

import java.util.Optional;

/** Looks up the salon membership of a logged-in identity (OIDC {@code sub}). */
public interface TenantMembershipResolver {

    /** @return the tenant context of the active staff member with this subject, if any. */
    Optional<TenantContext> resolve(String identitySubject);
}
