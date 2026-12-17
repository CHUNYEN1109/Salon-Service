package com.salon.staff;

import java.util.UUID;

/** Projection of the staff columns needed to build a tenant context. */
public interface StaffMembership {

    UUID getStaffId();

    UUID getSalonId();

    String getRole();
}
