package com.salon.client;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.salon.auth.SecurityConfig;
import com.salon.common.NotFoundException;
import com.salon.common.PageResponse;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantMembershipResolver;
import java.time.Instant;
import java.util.List;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(ClientController.class)
@Import(SecurityConfig.class)
class ClientControllerTest {

    private static final String SUBJECT = "kc-sub-1";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    TenantMembershipResolver memberships;

    @MockitoBean
    ClientService clientService;

    private final UUID clientId = UUID.randomUUID();

    @BeforeEach
    void activeStylist() {
        when(memberships.resolve(SUBJECT)).thenReturn(
            Optional.of(new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.STYLIST)));
    }

    private static RequestPostProcessor token() {
        return jwt().jwt(j -> j.subject(SUBJECT));
    }

    private ClientResponse priya() {
        return new ClientResponse(clientId, "Priya Nair", null, "07700 900214", HairType.WAVY, null, true,
            Instant.parse("2026-06-10T11:00:00Z"));
    }

    @Test
    void listPassesSearchCursorAndLimit() throws Exception {
        when(clientService.list("pri", "abc", 10)).thenReturn(
            new PageResponse<>(List.of(new ClientSummary(clientId, "Priya Nair", null)), "next"));

        mvc.perform(get("/api/clients").param("q", "pri").param("cursor", "abc").param("limit", "10").with(token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].fullName").value("Priya Nair"))
            .andExpect(jsonPath("$.nextCursor").value("next"));
    }

    @Test
    void createReturns201() throws Exception {
        when(clientService.create(any())).thenReturn(priya());

        mvc.perform(post("/api/clients").with(token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Priya Nair\",\"hairType\":\"WAVY\",\"photoConsent\":true}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(clientId.toString()))
            .andExpect(jsonPath("$.photoConsent").value(true));
    }

    @Test
    void createRejectsBlankNameAndBadEmailWithFieldErrors() throws Exception {
        mvc.perform(post("/api/clients").with(token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\" \",\"email\":\"not-an-email\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.errors[?(@.field == 'fullName')]").exists())
            .andExpect(jsonPath("$.errors[?(@.field == 'email')]").exists())
            .andExpect(jsonPath("$.errors[?(@.field == 'photoConsent')]").exists());
        verifyNoInteractions(clientService);
    }

    @Test
    void updateReplacesDetails() throws Exception {
        when(clientService.update(eq(clientId), any())).thenReturn(priya());

        mvc.perform(put("/api/clients/{id}", clientId).with(token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Priya Nair\",\"photoConsent\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Priya Nair"));
    }

    @Test
    void unknownClientIsNotFoundProblem() throws Exception {
        when(clientService.get(clientId)).thenThrow(new NotFoundException("Client not found"));

        mvc.perform(get("/api/clients/{id}", clientId).with(token()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.detail").value("Client not found"));
    }

    @Test
    void deleteErasesClient() throws Exception {
        mvc.perform(delete("/api/clients/{id}", clientId).with(token()))
            .andExpect(status().isNoContent());
        verify(clientService).delete(clientId);
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/api/clients")).andExpect(status().isUnauthorized());
    }
}
