package com.salon.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.salon.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Runs against a real server because MockMvc does not perform the servlet ERROR dispatch,
 * which is where public-URL errors used to be turned into 401s.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class SecurityHttpTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    private int get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test
    void unknownPublicPathReturns404Not401() throws Exception {
        assertThat(get("/api/public/does-not-exist")).isEqualTo(404);
    }

    @Test
    void healthIsPublic() throws Exception {
        assertThat(get("/actuator/health")).isEqualTo(200);
    }

    @Test
    void actuatorInfoIsNotPublic() throws Exception {
        assertThat(get("/actuator/info")).isEqualTo(401);
    }

    @Test
    void protectedApiStillRequiresToken() throws Exception {
        assertThat(get("/api/clients")).isEqualTo(401);
    }
}
