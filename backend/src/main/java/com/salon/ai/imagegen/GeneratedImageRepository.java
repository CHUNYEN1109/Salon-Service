package com.salon.ai.imagegen;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Tenant-filtered. Claiming queued jobs across salons is done by {@code ImageJobQueue}, not here. */
public interface GeneratedImageRepository extends JpaRepository<GeneratedImage, UUID> {

    List<GeneratedImage> findByRecommendedStyleIdInOrderByCreatedAtDescIdDesc(Collection<UUID> styleIds);
}
