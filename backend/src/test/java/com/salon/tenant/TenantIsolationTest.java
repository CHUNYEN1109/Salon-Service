package com.salon.tenant;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.salon.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * End to end through the real security filter chain, tenant resolution and Hibernate tenant
 * restriction: a user of salon A must not be able to see salon B's data.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TenantIsolationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    private UUID salonA;
    private String ownerOfASubject;
    private UUID stylistOfA;
    private UUID stylistOfB;

    @BeforeEach
    void twoSalons() {
        salonA = salon("Salon A");
        UUID salonB = salon("Salon B");
        ownerOfASubject = "sub-" + UUID.randomUUID();
        staff(salonA, ownerOfASubject, "OWNER", true);
        stylistOfA = staff(salonA, "sub-" + UUID.randomUUID(), "STYLIST", true);
        stylistOfB = staff(salonB, "sub-" + UUID.randomUUID(), "STYLIST", true);
    }

    private UUID salon(String name) {
        return jdbc.queryForObject("INSERT INTO salon (name) VALUES (?) RETURNING id", UUID.class, name);
    }

    private UUID staff(UUID salonId, String subject, String role, boolean active) {
        return jdbc.queryForObject("""
            INSERT INTO staff (salon_id, identity_subject, email, display_name, role, active)
            VALUES (?, ?, ?, 'Sam', ?, ?) RETURNING id""",
            UUID.class, salonId, subject, UUID.randomUUID() + "@example.com", role, active);
    }

    private static RequestPostProcessor tokenFor(String subject) {
        return jwt().jwt(j -> j.subject(subject).claim("email", "new@example.com").claim("name", "New Owner"));
    }

    @Test
    void staffOfSalonAGetsNotFoundForSalonBsStaff() throws Exception {
        mvc.perform(get("/api/staff/{id}", stylistOfB).with(tokenFor(ownerOfASubject)))
            .andExpect(status().isNotFound());
    }

    @Test
    void staffOfSalonACanReadOwnColleague() throws Exception {
        mvc.perform(get("/api/staff/{id}", stylistOfA).with(tokenFor(ownerOfASubject)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(stylistOfA.toString()));
    }

    @Test
    void meShowsTheCallersOwnSalonAndRole() throws Exception {
        mvc.perform(get("/api/me").with(tokenFor(ownerOfASubject)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("OWNER"))
            .andExpect(jsonPath("$.salon.id").value(salonA.toString()))
            .andExpect(jsonPath("$.salon.name").value("Salon A"));
    }

    @Test
    void deactivatedStaffIsForbidden() throws Exception {
        String subject = "sub-" + UUID.randomUUID();
        staff(salonA, subject, "STYLIST", false);

        mvc.perform(get("/api/me").with(tokenFor(subject)))
            .andExpect(status().isForbidden());
    }

    @Test
    void onboardingCreatesSalonWhoseOwnerCanUseTheApi() throws Exception {
        String subject = "sub-" + UUID.randomUUID();

        mvc.perform(post("/api/onboarding/salon").with(tokenFor(subject))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Fresh Cuts\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("OWNER"));

        mvc.perform(get("/api/me").with(tokenFor(subject)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("New Owner"))
            .andExpect(jsonPath("$.salon.name").value("Fresh Cuts"))
            .andExpect(jsonPath("$.salon.plan").value("TRIAL"));
    }

    @Test
    void onboardingTwiceIsAConflict() throws Exception {
        String subject = "sub-" + UUID.randomUUID();
        var request = post("/api/onboarding/salon").with(tokenFor(subject))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Fresh Cuts\"}");
        mvc.perform(request).andExpect(status().isCreated());

        mvc.perform(request).andExpect(status().isConflict());
    }

    @Test
    void existingStaffCannotOnboardAnotherSalon() throws Exception {
        mvc.perform(post("/api/onboarding/salon").with(tokenFor(ownerOfASubject))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Second Salon\"}"))
            .andExpect(status().isConflict());
    }
}
