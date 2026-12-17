package com.salon.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TenantIdentifierResolverTest {

    private final TenantIdentifierResolver resolver = new TenantIdentifierResolver();

    @Test
    void resolvesNoTenantWhenNothingIsBound() {
        assertThat(resolver.resolveCurrentTenantIdentifier()).isEqualTo(TenantIdentifierResolver.NO_TENANT);
    }

    @Test
    void resolvesTheBoundSalon() {
        TenantContext tenant = new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.STYLIST);

        UUID resolved = TenantScope.callAs(tenant, resolver::resolveCurrentTenantIdentifier);

        assertThat(resolved).isEqualTo(tenant.salonId());
    }

    @Test
    void bindingEndsWhenTheCallReturns() {
        TenantContext tenant = new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.OWNER);

        TenantScope.callAs(tenant, () -> null);

        assertThat(TenantScope.current()).isEmpty();
    }
}
