package com.salon.onboarding;

import com.salon.staff.MeResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/onboarding")
public class OnboardingController {

    private final OnboardingService onboarding;

    public OnboardingController(OnboardingService onboarding) {
        this.onboarding = onboarding;
    }

    /** Creates a salon with the caller as OWNER. 409 if the caller already belongs to a salon. */
    @PostMapping("/salon")
    public ResponseEntity<MeResponse> createSalon(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateSalonRequest request) {
        MeResponse me = onboarding.createSalon(OwnerClaims.from(jwt), request.name());
        return ResponseEntity.created(URI.create("/api/me")).body(me);
    }
}
