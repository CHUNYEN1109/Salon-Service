package com.salon.ai.recommendation;

import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantScope;
import java.util.UUID;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Runs style-idea generation off the request thread. The requester's tenant is bound again here,
 * before any transaction starts, because a {@link TenantScope} binding does not cross threads.
 */
@Component
class RecommendationRunner {

    private final RecommendationService service;

    RecommendationRunner(@org.springframework.context.annotation.Lazy RecommendationService service) {
        this.service = service;
    }

    @Async
    public void runAsync(TenantContext tenant, UUID recommendationId) {
        TenantScope.callAs(tenant, () -> {
            service.generate(recommendationId);
            return null;
        });
    }
}
