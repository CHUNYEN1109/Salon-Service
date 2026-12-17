package com.salon.common;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.salon.auth.SecurityConfig;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantMembershipResolver;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ApiInfoController.class)
@Import(SecurityConfig.class)
class ApiInfoControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    TenantMembershipResolver memberships;

    @Test
    void publicInfoIsAccessibleWithoutToken() throws Exception {
        mvc.perform(get("/api/public/info"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("salon-service"))
            .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void protectedEndpointRejectsMissingToken() throws Exception {
        mvc.perform(get("/api/clients"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointAcceptsValidTokenOfSalonMember() throws Exception {
        when(memberships.resolve(anyString())).thenReturn(Optional.of(
            new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.STYLIST)));

        // No controller is mapped yet, so an authenticated request gets past security and returns 404.
        mvc.perform(get("/api/clients").with(jwt()))
            .andExpect(status().isNotFound());
    }

    @Test
    void protectedEndpointForbidsValidTokenWithoutSalonMembership() throws Exception {
        when(memberships.resolve(anyString())).thenReturn(Optional.empty());

        mvc.perform(get("/api/clients").with(jwt()))
            .andExpect(status().isForbidden());
    }
}
