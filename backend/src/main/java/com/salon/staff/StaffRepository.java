package com.salon.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * JPQL/derived queries here are tenant-filtered by Hibernate ({@code @TenantId}). The two native
 * queries deliberately are not: they run before the caller's salon is known (login, onboarding)
 * and look up by the globally unique {@code identity_subject}.
 */
public interface StaffRepository extends JpaRepository<Staff, UUID> {

    List<Staff> findByActiveTrueOrderByDisplayNameAsc();

    @Query(nativeQuery = true, value = """
        SELECT id AS staffId, salon_id AS salonId, role AS role
        FROM staff WHERE identity_subject = :subject AND active""")
    Optional<StaffMembership> findActiveMembership(String subject);

    @Query(nativeQuery = true, value = "SELECT EXISTS (SELECT 1 FROM staff WHERE identity_subject = :subject)")
    boolean existsInAnySalon(String subject);
}
