package com.salon.ai.recommendation;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "recommended_style")
public class RecommendedStyle extends AssignedIdEntity {

    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "recommendation_id", nullable = false, updatable = false)
    private UUID recommendationId;

    @Column(nullable = false, updatable = false)
    private short position;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private String rationale;

    @Enumerated(EnumType.STRING)
    @Column(name = "maintenance_level", nullable = false)
    private MaintenanceLevel maintenanceLevel;

    @Column(name = "image_prompt", nullable = false)
    private String imagePrompt;

    @Column(name = "chosen_at")
    private Instant chosenAt;

    protected RecommendedStyle() {
    }

    RecommendedStyle(UUID id, UUID recommendationId, int position, StyleAdvice.Style style) {
        super(id);
        this.recommendationId = recommendationId;
        this.position = (short) position;
        this.name = style.name();
        this.description = style.description();
        this.rationale = style.rationale();
        this.maintenanceLevel = style.maintenanceLevel();
        this.imagePrompt = style.imagePrompt();
    }

    void choose(Instant now) {
        this.chosenAt = now;
    }

    void unchoose() {
        this.chosenAt = null;
    }

    public UUID getRecommendationId() {
        return recommendationId;
    }

    public int getPosition() {
        return position;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getRationale() {
        return rationale;
    }

    public MaintenanceLevel getMaintenanceLevel() {
        return maintenanceLevel;
    }

    public String getImagePrompt() {
        return imagePrompt;
    }

    public Instant getChosenAt() {
        return chosenAt;
    }
}
