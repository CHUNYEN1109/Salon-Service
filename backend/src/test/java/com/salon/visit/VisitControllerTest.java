package com.salon.visit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.salon.auth.SecurityConfig;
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

@WebMvcTest(VisitController.class)
@Import(SecurityConfig.class)
class VisitControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    TenantMembershipResolver memberships;

    @MockitoBean
    VisitService visitService;

    private final UUID clientId = UUID.randomUUID();
    private final UUID visitId = UUID.randomUUID();

    @BeforeEach
    void activeStylist() {
        when(memberships.resolve("sub")).thenReturn(
            Optional.of(new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.STYLIST)));
    }

    private static RequestPostProcessor token() {
        return jwt().jwt(j -> j.subject("sub"));
    }

    private VisitResponse visit() {
        return new VisitResponse(visitId, clientId, Instant.parse("2026-12-02T11:00:00Z"), "Balayage",
            List.of(ServiceType.HIGHLIGHTS), "Toner 9.1", null, null, null, null, null, List.of());
    }

    @Test
    void listsVisitsNewestFirst() throws Exception {
        when(visitService.list(clientId, null, 20)).thenReturn(new PageResponse<>(List.of(visit()), null));

        mvc.perform(get("/api/clients/{id}/visits", clientId).with(token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].styleName").value("Balayage"))
            .andExpect(jsonPath("$.items[0].services[0]").value("HIGHLIGHTS"));
    }

    @Test
    void createsVisit() throws Exception {
        when(visitService.create(eq(clientId), any())).thenReturn(visit());

        mvc.perform(post("/api/clients/{id}/visits", clientId).with(token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visitedAt\":\"2026-12-02T11:00:00Z\",\"styleName\":\"Balayage\",\"services\":[\"HIGHLIGHTS\"]}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(visitId.toString()));
    }

    @Test
    void rejectsMissingDateAndOutOfRangeRating() throws Exception {
        mvc.perform(post("/api/clients/{id}/visits", clientId).with(token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"styleName\":\"Balayage\",\"clientRating\":9}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[?(@.field == 'visitedAt')]").exists())
            .andExpect(jsonPath("$.errors[?(@.field == 'clientRating')]").exists());
        verifyNoInteractions(visitService);
    }

    @Test
    void rejectsUnknownServiceType() throws Exception {
        mvc.perform(post("/api/clients/{id}/visits", clientId).with(token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visitedAt\":\"2026-12-02T11:00:00Z\",\"styleName\":\"X\",\"services\":[\"MASSAGE\"]}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void deletesVisit() throws Exception {
        mvc.perform(delete("/api/visits/{id}", visitId).with(token())).andExpect(status().isNoContent());
        verify(visitService).delete(visitId);
    }
}
