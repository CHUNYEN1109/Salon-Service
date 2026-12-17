package com.salon.onboarding;

import com.salon.common.ConflictException;
import com.salon.common.UuidV7;
import com.salon.staff.MeResponse;
import com.salon.staff.NewOwner;
import com.salon.staff.StaffService;
import com.salon.tenant.SalonService;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates a salon and its first OWNER for a logged-in user who does not belong to a salon yet. */
@Service
public class OnboardingService {

    private final SalonService salons;
    private final StaffService staff;
    private final TransactionTemplate transaction;

    public OnboardingService(SalonService salons, StaffService staff, TransactionTemplate transaction) {
        this.salons = salons;
        this.staff = staff;
        this.transaction = transaction;
    }

    /**
     * The new salon's and owner's ids are generated up front and bound as the tenant <em>before</em>
     * the transaction opens, because Hibernate fixes a session's tenant when it is created.
     */
    public MeResponse createSalon(NewOwner owner, String salonName) {
        if (staff.isMemberOfAnySalon(owner.identitySubject())) {
            throw new ConflictException("You already belong to a salon");
        }
        TenantContext newTenant = new TenantContext(UuidV7.next(), UuidV7.next(), StaffRole.OWNER);
        return TenantScope.callAs(newTenant, () -> transaction.execute(status -> {
            salons.create(newTenant.salonId(), salonName.strip());
            return staff.createOwner(newTenant.staffId(), owner);
        }));
    }
}
