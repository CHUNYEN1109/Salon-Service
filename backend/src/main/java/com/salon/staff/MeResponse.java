package com.salon.staff;

import com.salon.tenant.SalonSummary;
import com.salon.tenant.StaffRole;
import java.util.UUID;

/** The logged-in staff member, their salon and role. */
public record MeResponse(UUID staffId, String email, String displayName, StaffRole role, SalonSummary salon) {

    static MeResponse of(Staff staff, SalonSummary salon) {
        return new MeResponse(staff.getId(), staff.getEmail(), staff.getDisplayName(), staff.getRole(), salon);
    }
}
