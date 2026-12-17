package com.salon.onboarding;

import com.salon.common.BadRequestException;
import com.salon.staff.NewOwner;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the new owner's identity from standard OIDC claims ({@code sub}, {@code email}, {@code name}). */
final class OwnerClaims {

    private static final int MAX_DISPLAY_NAME = 200;
    private static final int MAX_EMAIL = 320;

    private OwnerClaims() {
    }

    static NewOwner from(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null || email.length() < 3 || email.length() > MAX_EMAIL) {
            throw new BadRequestException("Your access token has no valid email claim");
        }
        return new NewOwner(jwt.getSubject(), email, displayName(jwt, email));
    }

    private static String displayName(Jwt jwt, String email) {
        String name = firstNonBlank(jwt.getClaimAsString("name"), jwt.getClaimAsString("preferred_username"), email);
        return name.length() > MAX_DISPLAY_NAME ? name.substring(0, MAX_DISPLAY_NAME) : name;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        throw new IllegalArgumentException("no non-blank value");
    }
}
