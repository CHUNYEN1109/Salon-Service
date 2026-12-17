package com.salon.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CurrentTenantTest {

    private final CurrentTenant currentTenant = new CurrentTenant();

    @Test
    void requireFailsWithNoTenantWhenNothingIsBound() {
        assertThatThrownBy(currentTenant::require).isInstanceOf(NoTenantException.class);
    }

    @Test
    void requireReturnsTheBoundTenant() {
        TenantContext tenant = new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.RECEPTION);

        assertThat(TenantScope.callAs(tenant, currentTenant::require)).isEqualTo(tenant);
    }
}
