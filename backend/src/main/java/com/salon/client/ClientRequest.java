package com.salon.client;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Create or replace a client's details. Never carries a salon id: that comes from the login. */
public record ClientRequest(
    @NotBlank @Size(max = 200) String fullName,
    @Email @Size(max = 320) String email,
    @Size(max = 40) String phone,
    HairType hairType,
    @Size(max = 4000) String hairNotes,
    /** Required, so that leaving it out of an update can never withdraw consent (which deletes photos). */
    @NotNull Boolean photoConsent) {
}
