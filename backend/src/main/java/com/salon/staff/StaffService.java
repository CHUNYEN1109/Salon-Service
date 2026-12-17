package com.salon.staff;

import com.salon.common.NotFoundException;
import com.salon.tenant.CurrentTenant;
import com.salon.tenant.SalonService;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StaffService {

    private final StaffRepository staff;
    private final SalonService salons;
    private final CurrentTenant currentTenant;

    public StaffService(StaffRepository staff, SalonService salons, CurrentTenant currentTenant) {
        this.staff = staff;
        this.salons = salons;
        this.currentTenant = currentTenant;
    }

    @Transactional(readOnly = true)
    public MeResponse me() {
        TenantContext tenant = currentTenant.require();
        Staff self = staff.findById(tenant.staffId()).orElseThrow(() -> new NotFoundException("Staff member not found"));
        return MeResponse.of(self, salons.currentSalon());
    }

    /** Ids of other salons' staff are indistinguishable from unknown ids (404). */
    @Transactional(readOnly = true)
    public StaffResponse get(UUID id) {
        currentTenant.require();
        return staff.findById(id).map(StaffResponse::of)
            .orElseThrow(() -> new NotFoundException("Staff member not found"));
    }

    public boolean isMemberOfAnySalon(String identitySubject) {
        return staff.existsInAnySalon(identitySubject);
    }

    /**
     * Must run inside the new salon's {@code TenantScope} with {@code staffId} as its staff id;
     * Hibernate stamps the salon id.
     */
    @Transactional
    public MeResponse createOwner(UUID staffId, NewOwner owner) {
        Staff saved = staff.save(
            new Staff(staffId, owner.identitySubject(), owner.email(), owner.displayName(), StaffRole.OWNER));
        return MeResponse.of(saved, salons.currentSalon());
    }
}
