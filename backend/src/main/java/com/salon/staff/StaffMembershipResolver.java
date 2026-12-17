package com.salon.staff;

import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantMembershipResolver;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Maps a login to its salon: inactive or unknown staff have no membership. */
@Service
public class StaffMembershipResolver implements TenantMembershipResolver {

    private final StaffRepository staff;

    public StaffMembershipResolver(StaffRepository staff) {
        this.staff = staff;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TenantContext> resolve(String identitySubject) {
        return staff.findActiveMembership(identitySubject)
            .map(m -> new TenantContext(m.getSalonId(), m.getStaffId(), StaffRole.valueOf(m.getRole())));
    }
}
