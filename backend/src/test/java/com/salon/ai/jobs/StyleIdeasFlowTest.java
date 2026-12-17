package com.salon.ai.jobs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.salon.InMemoryObjectStorage;
import com.salon.TestImages;
import com.salon.TestStorageConfiguration;
import com.salon.TestcontainersConfiguration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * The whole staff journey on real PostgreSQL: create a client with consent, record a visit, upload a
 * photo, ask for style ideas (offline advisor), let the worker make previews, then withdraw consent
 * and check every file is gone. Also checks another salon can reach none of it.
 */
@SpringBootTest(properties = "ai.style-advisor=fake")
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestStorageConfiguration.class})
class StyleIdeasFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    InMemoryObjectStorage storage;

    @Autowired
    ImageJobQueue queue;

    @Autowired
    ImageJobProcessor processor;

    private String subjectA;
    private String subjectB;

    @BeforeEach
    void twoSalons() {
        subjectA = staff(salon("Salon A"));
        subjectB = staff(salon("Salon B"));
        storage.objects.clear();
    }

    private UUID salon(String name) {
        return jdbc.queryForObject("INSERT INTO salon (name) VALUES (?) RETURNING id", UUID.class, name);
    }

    private String staff(UUID salonId) {
        String subject = "sub-" + UUID.randomUUID();
        jdbc.update("""
            INSERT INTO staff (salon_id, identity_subject, email, display_name, role, active)
            VALUES (?, ?, ?, 'Jess', 'STYLIST', true)""", salonId, subject, subject + "@example.com");
        return subject;
    }

    private static RequestPostProcessor as(String subject) {
        return jwt().jwt(j -> j.subject(subject));
    }

    private String body(String subject, org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    @Test
    void staffCanRecordHistoryGetStyleIdeasWithPreviewsAndWithdrawConsent() throws Exception {
        String client = body(subjectA, post("/api/clients").with(as(subjectA)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"fullName\":\"Priya Nair\",\"hairType\":\"WAVY\",\"photoConsent\":true}"));
        String clientId = JsonPath.read(client, "$.id");

        mvc.perform(post("/api/clients/{id}/visits", clientId).with(as(subjectA)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"visitedAt\":\"2026-12-02T11:00:00Z\",\"styleName\":\"Balayage\",\"services\":[\"HIGHLIGHTS\"]}"))
            .andExpect(status().isCreated());

        String photo = mvc.perform(multipart("/api/clients/{id}/photos", clientId)
                .file(new MockMultipartFile("file", "me.png", "image/png", TestImages.png()))
                .param("kind", "BEFORE").with(as(subjectA)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.contentType").value("image/png"))
            .andReturn().getResponse().getContentAsString();
        String photoId = JsonPath.read(photo, "$.id");

        String started = mvc.perform(post("/api/clients/{id}/recommendations", clientId).with(as(subjectA))
                .contentType(MediaType.APPLICATION_JSON).content("{\"photoId\":\"" + photoId + "\",\"brief\":\"Low upkeep\"}"))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn().getResponse().getContentAsString();
        String recId = JsonPath.read(started, "$.id");

        String done = awaitStatus(recId, "COMPLETED");
        assertThat(JsonPath.<List<?>>read(done, "$.styles")).hasSize(3);
        assertThat(JsonPath.<String>read(done, "$.styles[0].preview.status")).isEqualTo("QUEUED");

        // Another salon can't see or act on any of it.
        String styleId = JsonPath.read(done, "$.styles[0].id");
        mvc.perform(get("/api/clients/{id}", clientId).with(as(subjectB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/clients/{id}/visits", clientId).with(as(subjectB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/clients/{id}/photos", clientId).with(as(subjectB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/recommendations/{id}", recId).with(as(subjectB))).andExpect(status().isNotFound());
        mvc.perform(post("/api/recommended-styles/{id}/choose", styleId).with(as(subjectB))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/photos/{id}", photoId).with(as(subjectB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/clients").with(as(subjectB))).andExpect(jsonPath("$.items").isEmpty());

        // Worker makes the previews.
        int processed = 0;
        for (var job = queue.claimNext(); job.isPresent(); job = queue.claimNext()) {
            processor.process(job.get());
            processed++;
        }
        assertThat(processed).isEqualTo(3);
        mvc.perform(get("/api/recommendations/{id}", recId).with(as(subjectA)))
            .andExpect(jsonPath("$.styles[0].preview.status").value("SUCCEEDED"))
            .andExpect(jsonPath("$.styles[0].preview.url").value(org.hamcrest.Matchers.startsWith("https://storage.test/")));

        mvc.perform(post("/api/recommended-styles/{id}/choose", styleId).with(as(subjectA)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.styles[0].chosen").value(true))
            .andExpect(jsonPath("$.styles[1].chosen").value(false));
        assertThat(storage.objects).hasSize(4); // photo + 3 previews

        // Withdrawing consent deletes the photo, its AI data and every stored file.
        mvc.perform(put("/api/clients/{id}", clientId).with(as(subjectA)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Priya Nair\",\"photoConsent\":false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoConsent").value(false));
        assertThat(storage.objects).isEmpty();
        mvc.perform(get("/api/recommendations/{id}", recId).with(as(subjectA))).andExpect(status().isNotFound());
    }

    @Test
    void styleIdeasNeedPhotoConsent() throws Exception {
        String client = body(subjectA, post("/api/clients").with(as(subjectA)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"fullName\":\"No Consent\",\"photoConsent\":false}"));
        String clientId = JsonPath.read(client, "$.id");

        mvc.perform(post("/api/clients/{id}/recommendations", clientId).with(as(subjectA))
                .contentType(MediaType.APPLICATION_JSON).content("{\"photoId\":\"" + UUID.randomUUID() + "\"}"))
            .andExpect(status().isConflict());
        mvc.perform(multipart("/api/clients/{id}/photos", clientId)
                .file(new MockMultipartFile("file", "me.png", "image/png", TestImages.png()))
                .param("kind", "BEFORE").with(as(subjectA)))
            .andExpect(status().isConflict());
    }

    @Test
    void erasingAClientRemovesEverything() throws Exception {
        String client = body(subjectA, post("/api/clients").with(as(subjectA)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"fullName\":\"Erase Me\",\"photoConsent\":true}"));
        String clientId = JsonPath.read(client, "$.id");
        mvc.perform(multipart("/api/clients/{id}/photos", clientId)
                .file(new MockMultipartFile("file", "me.png", "image/png", TestImages.png()))
                .param("kind", "AFTER").with(as(subjectA)))
            .andExpect(status().isCreated());

        mvc.perform(delete("/api/clients/{id}", clientId).with(as(subjectA))).andExpect(status().isNoContent());

        mvc.perform(get("/api/clients/{id}", clientId).with(as(subjectA))).andExpect(status().isNotFound());
        assertThat(storage.objects).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM photo WHERE client_id = ?::uuid", Long.class, clientId)).isZero();
    }

    private String awaitStatus(String recId, String expected) throws Exception {
        String last = null;
        for (int i = 0; i < 100; i++) {
            last = mvc.perform(get("/api/recommendations/{id}", recId).with(as(subjectA)))
                .andReturn().getResponse().getContentAsString();
            if (expected.equals(JsonPath.read(last, "$.status"))) {
                return last;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Recommendation never reached " + expected + ": " + last);
    }
}
