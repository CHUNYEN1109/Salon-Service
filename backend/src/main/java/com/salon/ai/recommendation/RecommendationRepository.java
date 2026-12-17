package com.salon.ai.recommendation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

/** Tenant-filtered by Hibernate. */
public interface RecommendationRepository extends JpaRepository<Recommendation, UUID> {

    List<Recommendation> findByClientIdOrderByCreatedAtDescIdDesc(UUID clientId, Limit limit);

    /** For the monthly quota: requests made by the current salon since {@code since}. */
    long countByCreatedAtGreaterThanEqual(Instant since);
}
