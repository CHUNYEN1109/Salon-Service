package com.salon.staff;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.salon.auth.SecurityConfig;
import com.salon.common.NotFoundException;
import com.salon.tenant.SalonPlan;
import com.salon.tenant.SalonSummary;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantMembershipResolver;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StaffController.class)
@Import(SecurityConfig.class)
class StaffControllerTest {

    private static final String SUBJECT = "kc-sub-1";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    TenantMembershipResolver memberships;

    @MockitoBean
    StaffService staffService;

    private final UUID salonId = UUID.randomUUID();
    private final UUID staffId = UUID.randomUUID();

    private void givenActiveMember(StaffRole role) {
        when(memberships.resolve(SUBJECT)).thenReturn(Optional.of(new TenantContext(salonId, staffId, role)));
    }

    @Test
    void meReturnsProfileSalonAndRoleForActiveStaff() throws Exception {
        givenActiveMember(StaffRole.STYLIST);
        when(staffService.me()).thenReturn(new MeResponse(staffId, "sam@example.com", "Sam", StaffRole.STYLIST,
            new SalonSummary(salonId, "Cut Above", SalonPlan.TRIAL)));

        mvc.perform(get("/api/me").with(jwt().jwt(j -> j.subject(SUBJECT))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.staffId").value(staffId.toString()))
            .andExpect(jsonPath("$.role").value("STYLIST"))
            .andExpect(jsonPath("$.salon.id").value(salonId.toString()))
            .andExpect(jsonPath("$.salon.name").value("Cut Above"))
            .andExpect(jsonPath("$.salon.plan").value("TRIAL"));
    }

    @Test
    void meIsForbiddenWithProblemDetailForUnknownOrInactiveStaff() throws Exception {
        when(memberships.resolve(anyString())).thenReturn(Optional.empty());

        mvc.perform(get("/api/me").with(jwt().jwt(j -> j.subject(SUBJECT))))
            .andExpect(status().isForbidden())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.detail").isNotEmpty());
        verifyNoInteractions(staffService);
    }

    @Test
    void meRequiresAToken() throws Exception {
        mvc.perform(get("/api/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void getStaffReturnsColleague() throws Exception {
        givenActiveMember(StaffRole.OWNER);
        UUID colleague = UUID.randomUUID();
        when(staffService.get(colleague))
            .thenReturn(new StaffResponse(colleague, "rae@example.com", "Rae", StaffRole.RECEPTION, true));

        mvc.perform(get("/api/staff/{id}", colleague).with(jwt().jwt(j -> j.subject(SUBJECT))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(colleague.toString()))
            .andExpect(jsonPath("$.role").value("RECEPTION"));
    }

    @Test
    void getStaffReturnsNotFoundProblemDetailForUnknownId() throws Exception {
        givenActiveMember(StaffRole.OWNER);
        UUID unknown = UUID.randomUUID();
        when(staffService.get(unknown)).thenThrow(new NotFoundException("Staff member not found"));

        mvc.perform(get("/api/staff/{id}", unknown).with(jwt().jwt(j -> j.subject(SUBJECT))))
            .andExpect(status().isNotFound())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.detail").value("Staff member not found"));
    }

    @Test
    void getStaffRejectsMalformedIdWithProblemDetail() throws Exception {
        givenActiveMember(StaffRole.OWNER);

        mvc.perform(get("/api/staff/not-a-uuid").with(jwt().jwt(j -> j.subject(SUBJECT))))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
