package com.salon.staff;

import com.salon.tenant.StaffRole;
import java.util.UUID;

public record StaffResponse(UUID id, String email, String displayName, StaffRole role, boolean active) {

    static StaffResponse of(Staff staff) {
        return new StaffResponse(staff.getId(), staff.getEmail(), staff.getDisplayName(), staff.getRole(),
            staff.isActive());
    }
}
