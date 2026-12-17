package com.salon.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.salon.TestcontainersConfiguration;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantScope;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Keyset paging, search and tenant restriction of the client list on real PostgreSQL. */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ClientRepositoryTest {

    @Autowired
    ClientRepository clients;

    @Autowired
    JdbcTemplate jdbc;

    private UUID salonA;
    private TenantContext tenantA;

    @BeforeEach
    void data() {
        salonA = jdbc.queryForObject("INSERT INTO salon (name) VALUES ('A') RETURNING id", UUID.class);
        UUID salonB = jdbc.queryForObject("INSERT INTO salon (name) VALUES ('B') RETURNING id", UUID.class);
        tenantA = new TenantContext(salonA, UUID.randomUUID(), StaffRole.STYLIST);
        UUID priya = client(salonA, "Priya Nair", false);
        client(salonA, "ava Thompson", false);
        client(salonA, "Marcus Okafor", false);
        client(salonA, "Archived Person", true);
        client(salonB, "Bea Other Salon", false);
        jdbc.update("INSERT INTO visit (salon_id, client_id, visited_at, style_name) VALUES (?, ?, ?, 'Trim'), (?, ?, ?, 'Colour')",
            salonA, priya, Timestamp.from(Instant.parse("2026-10-14T11:00:00Z")),
            salonA, priya, Timestamp.from(Instant.parse("2026-12-02T11:00:00Z")));
    }

    private UUID client(UUID salon, String name, boolean archived) {
        return jdbc.queryForObject("INSERT INTO client (salon_id, full_name, archived_at) VALUES (?, ?, ?) RETURNING id",
            UUID.class, salon, name, archived ? Timestamp.from(Instant.now()) : null);
    }

    private List<ClientSummary> page(String pattern, String afterName, UUID afterId, int size) {
        return TenantScope.callAs(tenantA, () -> clients.findPage(pattern, afterName, afterId, Limit.of(size)));
    }

    @Test
    void listsOwnActiveClientsByNameCaseInsensitively() {
        assertThat(page(null, null, null, 10)).extracting(ClientSummary::fullName)
            .containsExactly("ava Thompson", "Marcus Okafor", "Priya Nair");
    }

    @Test
    void secondPageStartsAfterTheCursor() {
        List<ClientSummary> first = page(null, null, null, 2);
        ClientSummary last = first.getLast();

        assertThat(page(null, last.fullName().toLowerCase(), last.id(), 2)).extracting(ClientSummary::fullName)
            .containsExactly("Priya Nair");
    }

    @Test
    void searchMatchesAnywhereInTheName() {
        assertThat(page("%oka%", null, null, 10)).extracting(ClientSummary::fullName).containsExactly("Marcus Okafor");
    }

    @Test
    void includesLatestVisitTime() {
        assertThat(page("%priya%", null, null, 10)).singleElement()
            .extracting(ClientSummary::lastVisitAt).isEqualTo(Instant.parse("2026-12-02T11:00:00Z"));
    }
}
