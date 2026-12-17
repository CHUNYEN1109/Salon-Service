package com.salon.media;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PhotoRepository extends JpaRepository<Photo, UUID> {

    List<Photo> findByClientIdOrderByTakenAtDescIdDesc(UUID clientId, Limit limit);

    List<Photo> findByVisitIdInOrderByTakenAtAsc(Collection<UUID> visitIds);

    List<Photo> findByClientId(UUID clientId);

    /**
     * Storage keys of AI preview images made from this client's photos, so they can be deleted from
     * storage with the photos. Native SQL is not tenant-filtered, hence the explicit salon_id.
     */
    @Query(nativeQuery = true, value = """
        SELECT g.storage_key FROM generated_image g
        JOIN recommended_style s ON s.salon_id = g.salon_id AND s.id = g.recommended_style_id
        JOIN recommendation r ON r.salon_id = s.salon_id AND r.id = s.recommendation_id
        WHERE g.salon_id = :salonId AND r.client_id = :clientId AND g.storage_key IS NOT NULL""")
    List<String> generatedImageKeysForClient(UUID salonId, UUID clientId);

    /** Same as {@link #generatedImageKeysForClient} for previews made from one photo. */
    @Query(nativeQuery = true, value = """
        SELECT g.storage_key FROM generated_image g
        JOIN recommended_style s ON s.salon_id = g.salon_id AND s.id = g.recommended_style_id
        JOIN recommendation r ON r.salon_id = s.salon_id AND r.id = s.recommendation_id
        WHERE g.salon_id = :salonId AND r.source_photo_id = :photoId AND g.storage_key IS NOT NULL""")
    List<String> generatedImageKeysForPhoto(UUID salonId, UUID photoId);
}
