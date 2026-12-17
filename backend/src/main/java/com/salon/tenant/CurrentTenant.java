package com.salon.tenant;

import org.springframework.stereotype.Component;

/** Injectable access to the tenant of the current request, so services can be unit-tested. */
@Component
public class CurrentTenant {

    public TenantContext require() {
        return TenantScope.current().orElseThrow(NoTenantException::new);
    }
}
