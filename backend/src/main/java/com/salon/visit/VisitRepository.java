package com.salon.visit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** JPQL only: tenant-filtered by Hibernate. */
public interface VisitRepository extends JpaRepository<Visit, UUID> {

    /** A client's visits, newest first, keyset-paginated to match {@code visit_client_timeline_idx}. */
    @Query("""
        SELECT v FROM Visit v
        WHERE v.clientId = :clientId
          AND (CAST(:beforeAt AS Instant) IS NULL OR v.visitedAt < :beforeAt
               OR (v.visitedAt = :beforeAt AND v.id < :beforeId))
        ORDER BY v.visitedAt DESC, v.id DESC""")
    List<Visit> findPage(UUID clientId, Instant beforeAt, UUID beforeId, Limit limit);

    /** For AI prompts: the client's most recent visits. */
    List<Visit> findByClientIdOrderByVisitedAtDesc(UUID clientId, Limit limit);
}
