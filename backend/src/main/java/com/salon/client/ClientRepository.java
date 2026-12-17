package com.salon.client;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** All queries are JPQL and therefore tenant-filtered by Hibernate. */
public interface ClientRepository extends JpaRepository<Client, UUID> {

    /**
     * Active clients by name, keyset-paginated on {@code (lower(full_name), id)} to match
     * {@code client_active_by_name_idx}. {@code pattern} is a lower-case LIKE pattern or null.
     */
    @Query("""
        SELECT new com.salon.client.ClientSummary(c.id, c.fullName,
            (SELECT max(v.visitedAt) FROM Visit v WHERE v.clientId = c.id))
        FROM Client c
        WHERE c.archivedAt IS NULL
          AND (:pattern IS NULL OR lower(c.fullName) LIKE :pattern ESCAPE '\\')
          AND (:afterName IS NULL OR lower(c.fullName) > :afterName
               OR (lower(c.fullName) = :afterName AND c.id > :afterId))
        ORDER BY lower(c.fullName), c.id""")
    List<ClientSummary> findPage(String pattern, String afterName, UUID afterId, Limit limit);

    @Query("SELECT c FROM Client c WHERE c.id = :id AND c.archivedAt IS NULL")
    Optional<Client> findActive(UUID id);
}
