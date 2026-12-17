package com.salon.onboarding;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.salon.auth.SecurityConfig;
import com.salon.common.ConflictException;
import com.salon.staff.MeResponse;
import com.salon.staff.NewOwner;
import com.salon.tenant.SalonPlan;
import com.salon.tenant.SalonSummary;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantMembershipResolver;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(OnboardingController.class)
@Import(SecurityConfig.class)
class OnboardingControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    TenantMembershipResolver memberships;

    @MockitoBean
    OnboardingService onboarding;

    @BeforeEach
    void callerHasNoSalonYet() {
        when(memberships.resolve(anyString())).thenReturn(Optional.empty());
    }

    private static RequestPostProcessor newUserToken() {
        return jwt().jwt(j -> j.subject("kc-sub-new").claim("email", "olive@example.com").claim("name", "Olive Owner"));
    }

    private static MockHttpServletRequestBuilder createSalon(String json) {
        return post("/api/onboarding/salon").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void createsSalonForUserWithoutStaffRow() throws Exception {
        UUID salonId = UUID.randomUUID();
        when(onboarding.createSalon(any(), eq("Cut Above"))).thenReturn(new MeResponse(UUID.randomUUID(),
            "olive@example.com", "Olive Owner", StaffRole.OWNER, new SalonSummary(salonId, "Cut Above", SalonPlan.TRIAL)));

        mvc.perform(createSalon("{\"name\":\"Cut Above\"}").with(newUserToken()))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/me"))
            .andExpect(jsonPath("$.role").value("OWNER"))
            .andExpect(jsonPath("$.salon.id").value(salonId.toString()));
    }

    @Test
    void passesOwnerIdentityFromTokenClaims() throws Exception {
        mvc.perform(createSalon("{\"name\":\"Cut Above\"}").with(newUserToken()));

        verify(onboarding).createSalon(new NewOwner("kc-sub-new", "olive@example.com", "Olive Owner"), "Cut Above");
    }

    @Test
    void fallsBackToPreferredUsernameForDisplayName() throws Exception {
        var token = jwt().jwt(j -> j.subject("kc-sub-new").claim("email", "olive@example.com")
            .claim("preferred_username", "olive"));

        mvc.perform(createSalon("{\"name\":\"Cut Above\"}").with(token));

        verify(onboarding).createSalon(new NewOwner("kc-sub-new", "olive@example.com", "olive"), "Cut Above");
    }

    @Test
    void returnsConflictProblemDetailWhenCallerAlreadyBelongsToASalon() throws Exception {
        when(onboarding.createSalon(any(), anyString())).thenThrow(new ConflictException("You already belong to a salon"));

        mvc.perform(createSalon("{\"name\":\"Cut Above\"}").with(newUserToken()))
            .andExpect(status().isConflict())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.detail").value("You already belong to a salon"));
    }

    @Test
    void rejectsBlankSalonNameWithFieldErrors() throws Exception {
        mvc.perform(createSalon("{\"name\":\"  \"}").with(newUserToken()))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errors[0].field").value("name"));
        verifyNoInteractions(onboarding);
    }

    @Test
    void rejectsSalonNameLongerThan200Characters() throws Exception {
        mvc.perform(createSalon("{\"name\":\"" + "x".repeat(201) + "\"}").with(newUserToken()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void rejectsTokenWithoutEmailClaim() throws Exception {
        mvc.perform(createSalon("{\"name\":\"Cut Above\"}").with(jwt().jwt(j -> j.subject("kc-sub-new"))))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(onboarding);
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(createSalon("{\"name\":\"Cut Above\"}"))
            .andExpect(status().isUnauthorized());
    }
}
