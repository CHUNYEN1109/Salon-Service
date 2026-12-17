package com.salon.tenant;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalonService {

    private final SalonRepository salons;
    private final CurrentTenant currentTenant;

    public SalonService(SalonRepository salons, CurrentTenant currentTenant) {
        this.salons = salons;
        this.currentTenant = currentTenant;
    }

    /** The salon of the current request's tenant. */
    @Transactional(readOnly = true)
    public SalonSummary currentSalon() {
        UUID salonId = currentTenant.require().salonId();
        return salons.findById(salonId).map(SalonSummary::of).orElseThrow(NoTenantException::new);
    }

    @Transactional
    public SalonSummary create(UUID id, String name) {
        return SalonSummary.of(salons.save(new Salon(id, name)));
    }
}
