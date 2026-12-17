package com.salon.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.salon.TestcontainersConfiguration;
import com.salon.common.UuidV7;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantScope;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Proves the Hibernate {@code @TenantId} restriction on real PostgreSQL. Not wrapped in a test
 * transaction: Hibernate fixes a session's tenant when it opens, so each repository call must start
 * its own transaction inside {@link TenantScope}, exactly as in production.
 */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class StaffRepositoryTest {

    @Autowired
    StaffRepository staffRepository;

    @Autowired
    JdbcTemplate jdbc;

    private UUID salonA;
    private UUID salonB;
    private UUID ownerOfA;
    private UUID stylistOfB;

    @BeforeEach
    void twoSalons() {
        salonA = salon("A");
        salonB = salon("B");
        ownerOfA = staff(salonA, "OWNER", true);
        stylistOfB = staff(salonB, "STYLIST", true);
    }

    private UUID salon(String name) {
        return jdbc.queryForObject("INSERT INTO salon (name) VALUES (?) RETURNING id", UUID.class, name);
    }

    private UUID staff(UUID salonId, String role, boolean active) {
        return jdbc.queryForObject("""
            INSERT INTO staff (salon_id, identity_subject, email, display_name, role, active)
            VALUES (?, ?, ?, 'Sam', ?, ?) RETURNING id""",
            UUID.class, salonId, "sub-" + UUID.randomUUID(), UUID.randomUUID() + "@example.com", role, active);
    }

    private String subjectOf(UUID staffId) {
        return jdbc.queryForObject("SELECT identity_subject FROM staff WHERE id = ?", String.class, staffId);
    }

    private TenantContext ownerOfSalonA() {
        return new TenantContext(salonA, ownerOfA, StaffRole.OWNER);
    }

    @Test
    void findByIdHidesAnotherSalonsStaff() {
        var found = TenantScope.callAs(ownerOfSalonA(), () -> staffRepository.findById(stylistOfB));

        assertThat(found).isEmpty();
    }

    @Test
    void findByIdReturnsOwnSalonsStaff() {
        var found = TenantScope.callAs(ownerOfSalonA(), () -> staffRepository.findById(ownerOfA));

        assertThat(found).map(Staff::getSalonId).contains(salonA);
    }

    @Test
    void pagedListContainsOnlyOwnSalonsStaff() {
        var page = TenantScope.callAs(ownerOfSalonA(), () -> staffRepository.findAll(PageRequest.of(0, 50)));

        assertThat(page.getContent()).extracting(Staff::getSalonId).containsOnly(salonA);
        assertThat(page.getContent()).extracting(Staff::getId).contains(ownerOfA).doesNotContain(stylistOfB);
    }

    @Test
    void readsMatchNothingWhenNoTenantIsBound() {
        assertThat(staffRepository.findById(ownerOfA)).isEmpty();
        assertThat(staffRepository.count()).isZero();
    }

    @Test
    void saveStampsTheBoundSalonId() {
        UUID newStaffId = UuidV7.next();
        TenantContext tenant = ownerOfSalonA();

        TenantScope.callAs(tenant, () -> staffRepository.save(
            new Staff(newStaffId, "sub-" + newStaffId, newStaffId + "@example.com", "Rae", StaffRole.RECEPTION)));

        UUID stored = jdbc.queryForObject("SELECT salon_id FROM staff WHERE id = ?", UUID.class, newStaffId);
        assertThat(stored).isEqualTo(salonA);
    }

    @Test
    void activeMembershipIsFoundWithoutATenantBound() {
        var membership = staffRepository.findActiveMembership(subjectOf(stylistOfB));

        assertThat(membership).hasValueSatisfying(m -> {
            assertThat(m.getSalonId()).isEqualTo(salonB);
            assertThat(m.getStaffId()).isEqualTo(stylistOfB);
            assertThat(m.getRole()).isEqualTo("STYLIST");
        });
    }

    @Test
    void inactiveStaffHasNoActiveMembership() {
        UUID inactive = staff(salonA, "STYLIST", false);

        assertThat(staffRepository.findActiveMembership(subjectOf(inactive))).isEmpty();
    }

    @Test
    void existsInAnySalonIncludesInactiveStaff() {
        UUID inactive = staff(salonB, "RECEPTION", false);

        assertThat(staffRepository.existsInAnySalon(subjectOf(inactive))).isTrue();
        assertThat(staffRepository.existsInAnySalon("sub-nobody")).isFalse();
    }
}
