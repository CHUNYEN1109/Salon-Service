package com.salon.tenant;

/** A staff member's role within their salon; mapped to Spring authorities {@code ROLE_<name>}. */
public enum StaffRole {
    OWNER,
    STYLIST,
    RECEPTION;

    public String authority() {
        return "ROLE_" + name();
    }
}
