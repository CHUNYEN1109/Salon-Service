package com.salon.client;

import java.time.Instant;
import java.util.UUID;

public record ClientResponse(UUID id, String fullName, String email, String phone, HairType hairType,
        String hairNotes, boolean photoConsent, Instant photoConsentAt) {

    static ClientResponse of(Client c) {
        return new ClientResponse(c.getId(), c.getFullName(), c.getEmail(), c.getPhone(), c.getHairType(),
            c.getHairNotes(), c.hasPhotoConsent(), c.getPhotoConsentAt());
    }
}
