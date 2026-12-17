package com.salon.staff;

import com.salon.common.NotFoundException;
import com.salon.tenant.CurrentTenant;
import com.salon.tenant.SalonService;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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

    /** Active staff of the caller's salon, by name, for pickers such as "stylist". */
    @Transactional(readOnly = true)
    public List<StaffResponse> listActive() {
        currentTenant.require();
        return staff.findByActiveTrueOrderByDisplayNameAsc().stream().map(StaffResponse::of).toList();
    }

    /** Whether the id is a staff member (active or not) of the caller's salon. */
    @Transactional(readOnly = true)
    public boolean isMember(UUID staffId) {
        return staff.existsById(staffId);
    }

    /** Display names of the caller's salon's staff, by id; unknown ids are left out. */
    @Transactional(readOnly = true)
    public Map<UUID, String> displayNames(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return staff.findAllById(Set.copyOf(ids)).stream()
            .collect(Collectors.toMap(Staff::getId, Staff::getDisplayName));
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
