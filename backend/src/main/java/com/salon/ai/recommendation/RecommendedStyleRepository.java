package com.salon.ai.recommendation;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendedStyleRepository extends JpaRepository<RecommendedStyle, UUID> {

    List<RecommendedStyle> findByRecommendationIdInOrderByPositionAsc(Collection<UUID> recommendationIds);

    List<RecommendedStyle> findByRecommendationId(UUID recommendationId);
}
