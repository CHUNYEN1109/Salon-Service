package com.salon.ai.recommendation;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;

/** One request for AI style ideas from a client photo. */
@Entity
@Table(name = "recommendation")
public class Recommendation extends AssignedIdEntity {

    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Column(name = "source_photo_id", nullable = false, updatable = false)
    private UUID sourcePhotoId;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, String> preferences;

    @Column(nullable = false, updatable = false)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecommendationStatus status;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected Recommendation() {
    }

    Recommendation(UUID id, UUID clientId, UUID sourcePhotoId, UUID requestedBy, Map<String, String> preferences,
            String model) {
        super(id);
        this.clientId = clientId;
        this.sourcePhotoId = sourcePhotoId;
        this.requestedBy = requestedBy;
        this.preferences = preferences;
        this.model = model;
        this.status = RecommendationStatus.PENDING;
    }

    void complete(Instant now) {
        this.status = RecommendationStatus.COMPLETED;
        this.completedAt = now;
    }

    void fail(String message, Instant now) {
        this.status = RecommendationStatus.FAILED;
        this.errorMessage = message;
        this.completedAt = now;
    }

    public UUID getClientId() {
        return clientId;
    }

    public UUID getSourcePhotoId() {
        return sourcePhotoId;
    }

    public Map<String, String> getPreferences() {
        return preferences;
    }

    public String getModel() {
        return model;
    }

    public RecommendationStatus getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
