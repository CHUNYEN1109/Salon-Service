package com.salon.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.salon.TestcontainersConfiguration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Runs the Flyway migrations against real PostgreSQL and checks the guarantees the rest of the
 * app relies on: tenant isolation at the FK level, cascade rules for erasure, indexes on every
 * foreign key, and the shared conventions (UUIDv7 ids, updated_at trigger).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseSchemaTest {

    @Autowired
    JdbcTemplate jdbc;

    // ---- fixtures -------------------------------------------------------------------------

    private UUID salon(String name) {
        return jdbc.queryForObject("INSERT INTO salon (name) VALUES (?) RETURNING id", UUID.class, name);
    }

    private UUID staff(UUID salonId) {
        return jdbc.queryForObject("""
            INSERT INTO staff (salon_id, identity_subject, email, display_name, role)
            VALUES (?, ?, ?, 'Sam Stylist', 'STYLIST') RETURNING id""",
            UUID.class, salonId, UUID.randomUUID().toString(), UUID.randomUUID() + "@example.com");
    }

    private UUID client(UUID salonId) {
        return jdbc.queryForObject("""
            INSERT INTO client (salon_id, full_name, photo_consent, photo_consent_at)
            VALUES (?, 'Alex Client', true, now()) RETURNING id""", UUID.class, salonId);
    }

    private UUID visit(UUID salonId, UUID clientId, UUID stylistId) {
        return jdbc.queryForObject("""
            INSERT INTO visit (salon_id, client_id, stylist_id, visited_at, style_name, services)
            VALUES (?, ?, ?, now(), 'Textured bob', '{CUT}') RETURNING id""",
            UUID.class, salonId, clientId, stylistId);
    }

    private UUID photo(UUID salonId, UUID clientId) {
        return jdbc.queryForObject("""
            INSERT INTO photo (salon_id, client_id, kind, storage_key, content_type, size_bytes)
            VALUES (?, ?, 'AI_SOURCE', ?, 'image/jpeg', 1024) RETURNING id""",
            UUID.class, salonId, clientId, "photos/" + UUID.randomUUID());
    }

    private long count(String table, UUID salonId) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE salon_id = ?", Long.class, salonId);
    }

    // ---- tenant isolation -----------------------------------------------------------------

    @Test
    void visitCannotReferenceAnotherSalonsClient() {
        UUID salonA = salon("A");
        UUID salonB = salon("B");
        UUID clientOfA = client(salonA);

        assertThatThrownBy(() -> visit(salonB, clientOfA, null))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("visit_client_fk");
    }

    @Test
    void visitCannotBeAssignedToAnotherSalonsStylist() {
        UUID salonA = salon("A");
        UUID salonB = salon("B");
        UUID clientOfA = client(salonA);
        UUID stylistOfB = staff(salonB);

        assertThatThrownBy(() -> visit(salonA, clientOfA, stylistOfB))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("visit_stylist_fk");
    }

    @Test
    void everyTableExceptSalonIsTenantOwned() {
        List<String> tablesWithoutSalonId = jdbc.queryForList("""
            SELECT t.table_name FROM information_schema.tables t
            WHERE t.table_schema = 'public' AND t.table_type = 'BASE TABLE'
              AND t.table_name NOT IN ('salon', 'flyway_schema_history')
              AND NOT EXISTS (SELECT 1 FROM information_schema.columns c
                              WHERE c.table_schema = 'public' AND c.table_name = t.table_name
                                AND c.column_name = 'salon_id' AND c.is_nullable = 'NO')""",
            String.class);

        assertThat(tablesWithoutSalonId).as("tables missing a NOT NULL salon_id").isEmpty();
    }

    // ---- delete behaviour -----------------------------------------------------------------

    @Test
    void deletingStaffKeepsHistoryAndTenant() {
        UUID salonId = salon("A");
        UUID stylist = staff(salonId);
        UUID visitId = visit(salonId, client(salonId), stylist);

        jdbc.update("DELETE FROM staff WHERE id = ?", stylist);

        var row = jdbc.queryForMap("SELECT salon_id, stylist_id FROM visit WHERE id = ?", visitId);
        assertThat(row.get("stylist_id")).isNull();
        assertThat(row.get("salon_id")).isEqualTo(salonId);   // SET NULL (stylist_id) only, not salon_id
    }

    @Test
    void deletingClientErasesTheirHistoryPhotosAndAiData() {
        UUID salonId = salon("A");
        UUID clientId = client(salonId);
        visit(salonId, clientId, null);
        UUID photoId = photo(salonId, clientId);
        UUID recId = jdbc.queryForObject("""
            INSERT INTO recommendation (salon_id, client_id, source_photo_id, model)
            VALUES (?, ?, ?, 'claude-sonnet-5-5') RETURNING id""", UUID.class, salonId, clientId, photoId);
        UUID styleId = jdbc.queryForObject("""
            INSERT INTO recommended_style (salon_id, recommendation_id, position, name, description,
                                           rationale, maintenance_level, image_prompt)
            VALUES (?, ?, 1, 'Pixie', 'Short crop', 'Suits oval face', 'LOW', 'short pixie cut') RETURNING id""",
            UUID.class, salonId, recId);
        jdbc.update("INSERT INTO generated_image (salon_id, recommended_style_id, provider) VALUES (?, ?, 'stub')",
            salonId, styleId);

        jdbc.update("DELETE FROM client WHERE id = ?", clientId);

        for (String table : List.of("visit", "photo", "recommendation", "recommended_style", "generated_image")) {
            assertThat(count(table, salonId)).as(table).isZero();
        }
    }

    // ---- constraints ----------------------------------------------------------------------

    @Test
    void photoConsentRequiresTimestamp() {
        UUID salonId = salon("A");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO client (salon_id, full_name, photo_consent) VALUES (?, 'No Timestamp', true)", salonId))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("client_consent_timestamp");
    }

    @Test
    void unknownVisitServiceIsRejected() {
        UUID salonId = salon("A");
        UUID clientId = client(salonId);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO visit (salon_id, client_id, visited_at, style_name, services)
                VALUES (?, ?, now(), 'Bob', '{CUT,TATTOO}')""", salonId, clientId))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("visit_services_valid");
    }

    // ---- conventions ----------------------------------------------------------------------

    @Test
    void idsAreTimeOrderedUuidV7() {
        UUID first = salon("first");
        UUID second = salon("second");

        assertThat(first.version()).isEqualTo(7);
        // UUIDv7 orders by millisecond only (the remaining bits are random), so compare the
        // 48-bit timestamp prefix: a later row never gets an earlier timestamp.
        assertThat(second.getMostSignificantBits() >>> 16).isGreaterThanOrEqualTo(first.getMostSignificantBits() >>> 16);
    }

    @Test
    void updatedAtIsMaintainedByTrigger() throws InterruptedException {
        UUID salonId = salon("Before");
        var before = jdbc.queryForObject("SELECT updated_at FROM salon WHERE id = ?", java.time.OffsetDateTime.class, salonId);
        Thread.sleep(5);

        jdbc.update("UPDATE salon SET name = 'After' WHERE id = ?", salonId);

        var after = jdbc.queryForObject("SELECT updated_at FROM salon WHERE id = ?", java.time.OffsetDateTime.class, salonId);
        assertThat(after).isAfter(before);
    }

    @Test
    void connectionsHaveQueryAndIdleTransactionTimeouts() {
        assertThat(jdbc.queryForObject("SHOW statement_timeout", String.class)).isEqualTo("30s");
        assertThat(jdbc.queryForObject("SHOW idle_in_transaction_session_timeout", String.class)).isEqualTo("1min");
    }

    @Test
    void clientTimelinePageUsesKeysetIndex() {
        // Force index usage on the near-empty test table so the planner's choice reflects the index shape.
        String plan = jdbc.execute((java.sql.Connection connection) -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SET enable_seqscan = off");
                var result = statement.executeQuery("""
                    EXPLAIN (COSTS OFF)
                    SELECT id FROM visit
                    WHERE salon_id = '0190a0a0-0000-7000-8000-000000000001'
                      AND client_id = '0190a0a0-0000-7000-8000-000000000002'
                      AND (visited_at, id) < ('2026-01-01T00:00:00Z', '0190a0a0-0000-7000-8000-000000000003')
                    ORDER BY visited_at DESC, id DESC LIMIT 20""");
                var lines = new StringBuilder();
                while (result.next()) {
                    lines.append(result.getString(1)).append('\n');
                }
                statement.execute("RESET enable_seqscan");
                return lines.toString();
            }
        });

        assertThat(plan).contains("visit_client_timeline_idx").doesNotContain("Sort");
    }

    @Test
    void everyForeignKeyIsCoveredByAnIndex() {
        // An index covers an FK when the FK's columns are exactly the index's leading columns.
        List<String> uncovered = jdbc.queryForList("""
            SELECT c.conrelid::regclass || '.' || c.conname
            FROM pg_constraint c
            WHERE c.contype = 'f' AND c.connamespace = 'public'::regnamespace
              AND NOT EXISTS (
                SELECT 1 FROM pg_index i
                WHERE i.indrelid = c.conrelid
                  AND (i.indkey::int2[])[0:cardinality(c.conkey) - 1] @> c.conkey
                  AND (i.indkey::int2[])[0:cardinality(c.conkey) - 1] <@ c.conkey)""",
            String.class);

        assertThat(uncovered).as("foreign keys without a supporting index").isEmpty();
    }
}
